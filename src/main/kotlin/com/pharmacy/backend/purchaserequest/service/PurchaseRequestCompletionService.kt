package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import com.pharmacy.backend.purchase.repository.PurchaseTransactionDetailRepository
import com.pharmacy.backend.purchaserequest.dto.purchaseLifecycleContext
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestActionCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestDto
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestDetailRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestHeaderRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PurchaseRequestCompletionService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val headerRepository: PurchaseRequestHeaderRepository,
    private val detailRepository: PurchaseRequestDetailRepository,
    private val purchaseDetailRepository: PurchaseTransactionDetailRepository,
    private val payableAccountRepository: SupplierPayableAccountRepository,
    private val payableLedgerRepository: SupplierPayableLedgerRepository,
    private val variantRepository: ProductVariantRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val appUserRepository: AppUserRepository,
    private val supplierRepository: SupplierRepository,
    private val inventoryService: InventoryService,
    private val statementService: PurchaseStatementService,
    private val requestService: PurchaseRequestService,
    private val auditEventRepository: AuditEventRepository,
    private val securityAuditService: SecurityAuditService,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional
    fun complete(command: PurchaseRequestActionCommandDto): PurchaseRequestDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SUPPLIER_ROLE)
        val payloadHash = hash("${command.requestId}|${command.versionToken}")
        auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId,
            ACTION_COMPLETE,
            command.idempotencyKey,
        )?.let { event ->
            if (event.payloadHash != payloadHash || event.resultReferenceId != command.requestId) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return requestService.get(command.actor, command.requestId)
        }
        val supplierUser = appUserRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.actor.userId,
        )?.takeIf { it.status == ACTIVE }
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val actorSupplierId = supplierUser.supplierId
            ?: supplierRepository.findByTenantIdAndSupplierUserId(
                command.actor.tenantId,
                command.actor.userId,
            )?.id
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val request = headerRepository.findForUpdate(command.actor.tenantId, command.requestId)
            ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_NOT_FOUND)
        if (request.supplierId != actorSupplierId) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        supplierRepository.findByTenantIdAndId(request.tenantId, request.supplierId)
            ?.takeIf { it.active && it.supplierRequestEnabled }
            ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        if (request.entityVersion != command.versionToken) {
            throw BusinessException(ErrorCode.PURCHASE_REQUEST_VERSION_CONFLICT)
        }
        if (request.status != SUPPLIER_REVIEWING) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val details = detailRepository
            .findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(
                request.tenantId,
                request.id,
            )
        if (details.isEmpty()) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val payable = payableAccountRepository.findForUpdate(
            request.tenantId,
            request.supplierPayableAccountId,
        ) ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        if (
            !payable.active ||
            payable.supplierId != request.supplierId ||
            payable.responsibleUserId != request.requesterUserId
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }

        val now = clock.instant()
        val today = businessDate(request.tenantId)
        val variants = variantRepository.findAllByTenantIdAndIdIn(
            request.tenantId,
            details.map { it.productVariantId },
        ).associateBy { it.id }
        if (variants.size != details.map { it.productVariantId }.distinct().size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val purchaseProductIds = details.filter { it.lineAction == PURCHASE }
            .map { variants.getValue(it.productVariantId).productId }.distinct()
        val dispatchPrices = productPriceRepository.findAllEffectivePrices(
            request.tenantId,
            purchaseProductIds,
            today,
            DISPATCH_PRICE_TYPE,
        ).associateBy { it.productId }
        if (dispatchPrices.size != purchaseProductIds.size) {
            throw BusinessException(ErrorCode.PURCHASE_REQUEST_PRICE_NOT_AVAILABLE)
        }
        val confirmedGross = details
            .filter { it.lineAction == PURCHASE }
            .fold(ZERO) { total, detail -> total + detail.confirmedPurchaseAmount }
        val confirmedReturn = details
            .filter { it.lineAction == RETURN }
            .fold(ZERO) { total, detail -> total + detail.confirmedPurchaseAmount }
        val confirmedTotal = confirmedGross - confirmedReturn
        if (
            details.none { it.lineAction == PURCHASE } ||
            details.any { it.lineAction !in LINE_ACTIONS } ||
            confirmedTotal < ZERO
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val transaction = PurchaseTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = request.tenantId,
            supplierId = request.supplierId,
            stockLocationId = request.destinationStockLocationId,
            courierShipmentId = null,
            originalTransactionId = null,
            purchaserUserId = request.requesterUserId,
            status = POSTED,
            purchaseType = CAR_RECEIPT,
            transactionDate = today,
            totalAmount = confirmedTotal,
            postedAt = now,
            postedByUserId = command.actor.userId,
            idempotencyKey = "purchase-request:${command.idempotencyKey}",
            note = "Purchase request ${request.requestNo}",
            createdAt = now,
            updatedAt = now,
            entityVersion = 1,
            purchaseRequestHeaderId = request.id,
            supplierPayableAccountId = payable.id,
            calculatedPurchaseAmount = confirmedTotal,
            purchaseSupplyAmount = InclusiveWonTax.split(confirmedTotal).supply,
            purchaseVatAmount = InclusiveWonTax.split(confirmedTotal).vat,
            invoiceDifferenceAmount = ZERO,
            invoiceAdjustmentReason = null,
            confirmedByAdminUserId = null,
            grossPurchaseAmount = confirmedGross,
            returnAmount = confirmedReturn,
        )
        jpaInsertRepository.insert(transaction)
        val transactionDetails = details.map { detail ->
            val variant = variants.getValue(detail.productVariantId)
            val isReturn = detail.lineAction == RETURN
            val dispatchPrice = if (isReturn) null else dispatchPrices.getValue(variant.productId)
            val companyUnitCost = if (isReturn) {
                null
            } else {
                detail.confirmedPurchaseAmount.divide(
                    detail.receivedBaseQuantity.toBigDecimal(),
                    InventoryService.COST_SCALE,
                    RoundingMode.HALF_UP,
                )
            }
            val internalSupplyAmount = if (isReturn) {
                null
            } else {
                requireNotNull(dispatchPrice).dispatchUnitPrice
                    .multiply(detail.chargeableBaseQuantity.toBigDecimal())
                    .setScale(0, RoundingMode.HALF_UP)
            }
            val internalSupplyUnitCost = if (isReturn) {
                null
            } else {
                requireNotNull(internalSupplyAmount).divide(
                    detail.receivedBaseQuantity.toBigDecimal(),
                    InventoryService.COST_SCALE,
                    RoundingMode.HALF_UP,
                )
            }
            val inventoryQuantityDelta = if (isReturn) {
                -detail.chargeableBaseQuantity
            } else {
                detail.receivedBaseQuantity
            }
            val signedPurchaseAmount = if (isReturn) {
                -detail.confirmedPurchaseAmount
            } else {
                detail.confirmedPurchaseAmount
            }
            PurchaseTransactionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = request.tenantId,
                purchaseTransactionId = transaction.id,
                productVariantId = detail.productVariantId,
                supplierProductMappingId = detail.supplierProductId,
                packUnitId = detail.chargeableProductPackUnitId,
                packCount = detail.chargeableEnteredQuantity,
                conversionQuantitySnapshot = detail.chargeableBaseUnitsPerUnitSnapshot,
                purchasedBaseQuantity = detail.chargeableBaseQuantity,
                bonusBaseQuantity = detail.bonusBaseQuantity,
                bonusPackUnitId = detail.bonusProductPackUnitId,
                bonusPackCount = detail.bonusEnteredQuantity,
                bonusConversionQuantitySnapshot = detail.bonusBaseUnitsPerUnitSnapshot,
                totalReceivedBaseQuantity = detail.receivedBaseQuantity,
                purchaseBaseUnitPriceSnapshot = detail.confirmedPurchaseBaseUnitPriceSnapshot,
                purchaseAmount = detail.confirmedPurchaseAmount,
                effectiveUnitCost = companyUnitCost,
                createdAt = now,
                purchaseRequestDetailId = detail.id,
                allocatedInvoiceAdjustmentAmount = ZERO,
                inventoryCostAmount = if (isReturn) ZERO else detail.confirmedPurchaseAmount,
                dispatchProductPriceId = dispatchPrice?.id,
                dispatchUnitPriceSnapshot = dispatchPrice?.dispatchUnitPrice,
                internalSupplyAmount = internalSupplyAmount,
                effectiveInternalSupplyUnitCost = internalSupplyUnitCost,
                carReceiptCompanyMarginAmount = internalSupplyAmount?.minus(
                    detail.confirmedPurchaseAmount,
                ),
                lineAction = detail.lineAction,
                inventoryBaseQuantityDelta = inventoryQuantityDelta,
                signedPurchaseAmount = signedPurchaseAmount,
                returnReasonCode = detail.lineReturnReasonCode,
                returnMemo = detail.lineReturnMemo,
                chargeableUnitCodeSnapshot = detail.chargeableUnitCodeSnapshot,
                bonusUnitCodeSnapshot = detail.bonusUnitCodeSnapshot,
                supplierProductPriceId = detail.requestedSupplierProductPriceId,
            ).also { transactionDetail ->
                jpaInsertRepository.insert(transactionDetail)
                transactionDetail.inventoryMovementId = inventoryService.applyMovement(
                    InventoryMovementCommandDto(
                        tenantId = request.tenantId,
                        stockLocationId = request.destinationStockLocationId,
                        productVariantId = detail.productVariantId,
                        movementType = if (isReturn) {
                            InventoryService.SUPPLIER_RETURN_OUT
                        } else {
                            InventoryService.PURCHASE_IN
                        },
                        signedQuantity = inventoryQuantityDelta,
                        unitCostSnapshot = companyUnitCost ?: ZERO_COST,
                        internalSupplyUnitCostSnapshot = internalSupplyUnitCost ?: ZERO_COST,
                        sourceType = "purchase_transaction_detail",
                        sourceId = transactionDetail.id,
                        sourceLineId = transactionDetail.id,
                        occurredAt = now,
                        idempotencyKey = "${command.idempotencyKey}:inventory:${detail.id}",
                        createdByUserId = command.actor.userId,
                    ),
                ).id
            }
        }
        val previousPayable = payable.currentPayableAmountCache
        val currentPayable = previousPayable + confirmedTotal
        val sequence = (
            payableLedgerRepository
                .findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
                    request.tenantId,
                    payable.id,
                )?.ledgerSequenceNo ?: 0L
            ) + 1L
        jpaInsertRepository.insert(
            SupplierPayableLedgerEntity(
                id = UUID.randomUUID(),
                tenantId = request.tenantId,
                supplierPayableAccountId = payable.id,
                ledgerSequenceNo = sequence,
                effectiveBusinessDate = today,
                entryType = PURCHASE_ENTRY,
                amountDelta = confirmedTotal,
                balanceAfter = currentPayable,
                sourcePurchaseTransactionId = transaction.id,
                sourceSupplierPaymentId = null,
                reversalOfSupplierPayableLedgerId = null,
                idempotencyKey = "${command.idempotencyKey}:payable",
                createdByUserId = command.actor.userId,
                createdAt = now,
            ),
        )
        payable.currentPayableAmountCache = currentPayable
        payable.updatedAt = now
        val transactionDetailsByLine = transactionDetails.associateBy {
            requireNotNull(it.purchaseRequestDetailId)
        }
        val statement = statementService.createFinalStatement(
            request = request,
            details = details,
            purchaseTransactionId = transaction.id,
            transactionDetailsByRequestLine = transactionDetailsByLine,
            previousPayable = previousPayable,
            currentPayable = currentPayable,
            issuedBy = command.actor.userId,
        )
        request.status = COMPLETED
        request.confirmedTotalAmount = confirmedTotal
        request.supplierFinalGrossPurchaseAmount = confirmedGross
        request.supplierFinalReturnAmount = confirmedReturn
        request.completedAt = now
        request.completedBySupplierUserId = command.actor.userId
        request.postedPurchaseTransactionId = transaction.id
        request.finalPurchaseStatementId = statement.id
        request.updatedByUserId = command.actor.userId
        request.updatedAt = now
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = ACTION_COMPLETE,
                entityType = "purchase_request_header",
                entityId = request.id,
                idempotencyKey = command.idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = request.id,
                metadata = mapOf(
                    "purchase_transaction_id" to transaction.id.toString(),
                    "purchase_statement_id" to statement.id.toString(),
                ) + purchaseLifecycleContext(request.revisionNo, SUPPLIER_REVIEWING, COMPLETED),
            ),
        )
        headerRepository.flush()
        purchaseDetailRepository.flush()
        return requestService.get(command.actor, request.id)
    }

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private companion object {
        val ZERO: BigDecimal = BigDecimal.ZERO.setScale(0)
        val ZERO_COST: BigDecimal = BigDecimal.ZERO.setScale(InventoryService.COST_SCALE)
        const val ACTIVE = "active"
        const val SUPPLIER_REVIEWING = "supplier_reviewing"
        const val COMPLETED = "completed"
        const val POSTED = "posted"
        const val CAR_RECEIPT = "car_receipt"
        const val DISPATCH_PRICE_TYPE = "dispatch"
        const val PURCHASE_ENTRY = "purchase"
        const val PURCHASE = "purchase"
        const val RETURN = "return"
        val LINE_ACTIONS = setOf(PURCHASE, RETURN)
        val ACTION_COMPLETE = BusinessAuditAction.PURCHASE_REQUEST_COMPLETED.code
    }
}
