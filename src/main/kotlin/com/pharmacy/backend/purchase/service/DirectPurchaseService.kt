package com.pharmacy.backend.purchase.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.math.inventoryQuantity
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.purchase.dto.CompleteDirectPurchaseCommandDto
import com.pharmacy.backend.purchase.dto.DirectPurchaseLineCommandDto
import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import com.pharmacy.backend.purchase.mapper.PurchaseEntityMapper
import com.pharmacy.backend.purchase.repository.PurchaseTransactionDetailRepository
import com.pharmacy.backend.purchase.repository.PurchaseTransactionHeaderRepository
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.purchaserequest.service.PurchaseStatementService
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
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
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort

@Service
class DirectPurchaseService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val headerRepository: PurchaseTransactionHeaderRepository,
    private val detailRepository: PurchaseTransactionDetailRepository,
    private val supplierRepository: SupplierRepository,
    private val supplierProductRepository: SupplierProductMappingRepository,
    private val supplierPriceRepository: SupplierProductPriceRepository,
    private val variantRepository: ProductVariantRepository,
    private val packUnitRepository: PackUnitRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val appUserRepository: AppUserRepository,
    private val payableAccountRepository: SupplierPayableAccountRepository,
    private val payableLedgerRepository: SupplierPayableLedgerRepository,
    private val inventoryService: InventoryService,
    private val statementService: PurchaseStatementService,
    private val mapper: PurchaseEntityMapper,
    private val auditEventRepository: AuditEventRepository,
    private val securityAuditService: SecurityAuditService,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(actor: ActorDto, page: Int, size: Int): PageResultDto<PurchaseTransactionDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        val transactions = headerRepository
            .findAllByTenantIdAndPurchaseTypeAndPurchaserUserIdAndPurchaseRequestHeaderIdIsNull(
            actor.tenantId,
            CAR_RECEIPT,
            actor.userId,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "transactionDate", "createdAt", "id")),
        )
        val detailsByHeader = if (transactions.isEmpty) {
            emptyMap()
        } else {
            detailRepository
                .findAllByTenantIdAndPurchaseTransactionIdInOrderByPurchaseTransactionIdAscCreatedAtAsc(
                    actor.tenantId,
                    transactions.content.map { it.id },
                ).groupBy { it.purchaseTransactionId }
        }
        return PageResultDto(
            items = transactions.content.map { header ->
                mapper.toDto(header).copy(
                    details = detailsByHeader[header.id].orEmpty().map(mapper::toDto),
                )
            },
            page = transactions.number,
            size = transactions.size,
            totalElements = transactions.totalElements,
            totalPages = transactions.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, transactionId: UUID): PurchaseTransactionDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        val header = findAuthorized(actor, transactionId)
        val details = detailRepository.findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
            actor.tenantId,
            header.id,
        )
        return mapper.toDto(header).copy(details = details.map(mapper::toDto))
    }

    @Transactional(readOnly = true)
    fun statement(actor: ActorDto, transactionId: UUID): PurchaseStatementDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        findAuthorized(actor, transactionId)
        return statementService.getDirectStatement(actor, transactionId)
    }

    @Transactional
    fun complete(command: CompleteDirectPurchaseCommandDto): PurchaseTransactionDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SALES_REP_ROLE)
        validateLines(command.lines)
        val payloadHash = hash(
            listOf(command.supplierId, canonicalLines(command.lines)).joinToString("|"),
        )
        auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId,
            ACTION_COMPLETE,
            command.idempotencyKey,
        )?.let { event ->
            val transactionId = event.resultReferenceId
            if (event.payloadHash != payloadHash || transactionId == null) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return detailedDto(command.actor.tenantId, transactionId)
        }
        val supplier = supplierRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.supplierId,
        )?.takeIf { it.active && it.status == ACTIVE && it.directPurchaseEnabled }
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        val purchaser = appUserRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.actor.userId,
        )?.takeIf { it.status == ACTIVE && it.role == AuthorizationService.SALES_REP_ROLE }
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val location = inventoryService.getVehicleLocation(command.actor)
        val transactionDate = businessDate(command.actor.tenantId)
        val now = clock.instant()
        val payable = payableAccountRepository.findForUpdateBySupplierAndResponsibleUser(
            command.actor.tenantId,
            supplier.id,
            purchaser.id,
        ) ?: SupplierPayableAccountEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            supplierId = supplier.id,
            responsibleUserId = purchaser.id,
            currentPayableAmountCache = ZERO,
            payableVersion = 0,
            active = true,
            createdAt = now,
            updatedAt = now,
        ).also(jpaInsertRepository::insert)
        if (!payable.active) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)

        val calculatedLines = calculateLines(command, transactionDate)
        val gross = calculatedLines.filter { it.action == PURCHASE }
            .fold(ZERO) { total, line -> total + line.amount }
        val returns = calculatedLines.filter { it.action == RETURN }
            .fold(ZERO) { total, line -> total + line.amount }
        val net = gross - returns
        if (net < ZERO) throw BusinessException(ErrorCode.VALIDATION_FAILED)

        val transaction = PurchaseTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            supplierId = supplier.id,
            stockLocationId = location.id,
            courierShipmentId = null,
            originalTransactionId = null,
            purchaserUserId = purchaser.id,
            status = POSTED,
            purchaseType = CAR_RECEIPT,
            transactionDate = transactionDate,
            totalAmount = net,
            postedAt = now,
            postedByUserId = purchaser.id,
            idempotencyKey = command.idempotencyKey,
            note = "현장 직접매입",
            createdAt = now,
            updatedAt = now,
            entityVersion = 1,
            purchaseRequestHeaderId = null,
            supplierPayableAccountId = payable.id,
            calculatedPurchaseAmount = net,
            purchaseSupplyAmount = InclusiveWonTax.split(net).supply,
            purchaseVatAmount = InclusiveWonTax.split(net).vat,
            invoiceDifferenceAmount = ZERO,
            invoiceAdjustmentReason = null,
            confirmedByAdminUserId = null,
            grossPurchaseAmount = gross,
            returnAmount = returns,
        )
        jpaInsertRepository.insert(transaction)
        val details = calculatedLines.mapIndexed { index, line ->
            val isReturn = line.action == RETURN
            val receivedQuantity = if (isReturn) 0 else line.baseQuantity
            val signedQuantity = if (isReturn) -line.baseQuantity else receivedQuantity
            val signedAmount = if (isReturn) -line.amount else line.amount
            val effectiveCost = if (isReturn) null else line.unitPrice.setScale(
                InventoryService.COST_SCALE,
            )
            val internalSupplyAmount = if (isReturn) {
                null
            } else {
                requireNotNull(line.dispatchUnitPrice)
                    .multiply(line.baseQuantity.toBigDecimal())
                    .setScale(0, RoundingMode.HALF_UP)
            }
            val internalSupplyUnitCost = if (isReturn) {
                null
            } else {
                requireNotNull(internalSupplyAmount).divide(
                    receivedQuantity.toBigDecimal(),
                    InventoryService.COST_SCALE,
                    RoundingMode.HALF_UP,
                )
            }
            PurchaseTransactionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                purchaseTransactionId = transaction.id,
                productVariantId = line.command.productVariantId,
                supplierProductMappingId = line.command.supplierProductId,
                packUnitId = line.command.packUnitId,
                packCount = line.command.quantity,
                conversionQuantitySnapshot = line.conversionQuantity,
                purchasedBaseQuantity = line.baseQuantity,
                bonusBaseQuantity = 0,
                bonusPackUnitId = null,
                bonusPackCount = 0,
                bonusConversionQuantitySnapshot = null,
                totalReceivedBaseQuantity = receivedQuantity,
                purchaseBaseUnitPriceSnapshot = line.unitPrice,
                purchaseAmount = line.amount,
                effectiveUnitCost = effectiveCost,
                createdAt = now,
                purchaseRequestDetailId = null,
                allocatedInvoiceAdjustmentAmount = ZERO,
                inventoryCostAmount = if (isReturn) ZERO else line.amount,
                dispatchProductPriceId = if (isReturn) null else line.dispatchProductPriceId,
                dispatchUnitPriceSnapshot = if (isReturn) null else line.dispatchUnitPrice,
                internalSupplyAmount = internalSupplyAmount,
                effectiveInternalSupplyUnitCost = internalSupplyUnitCost,
                carReceiptCompanyMarginAmount = internalSupplyAmount?.minus(line.amount),
                lineAction = line.action,
                inventoryBaseQuantityDelta = signedQuantity,
                signedPurchaseAmount = signedAmount,
                returnReasonCode = normalize(line.command.returnReasonCode),
                returnMemo = normalize(line.command.returnMemo),
                chargeableUnitCodeSnapshot = line.unitCode,
                bonusUnitCodeSnapshot = null,
                supplierProductPriceId = line.supplierProductPriceId,
                promotionMemo = null,
                memo = "direct-line-${index + 1}",
            ).also { detail ->
                jpaInsertRepository.insert(detail)
                detail.inventoryMovementId = inventoryService.applyMovement(
                    InventoryMovementCommandDto(
                        tenantId = transaction.tenantId,
                        stockLocationId = location.id,
                        productVariantId = detail.productVariantId,
                        movementType = if (isReturn) {
                            InventoryService.SUPPLIER_RETURN_OUT
                        } else {
                            InventoryService.PURCHASE_IN
                        },
                        signedQuantity = signedQuantity,
                        unitCostSnapshot = effectiveCost ?: ZERO_COST,
                        internalSupplyUnitCostSnapshot = internalSupplyUnitCost ?: ZERO_COST,
                        sourceType = "purchase_transaction_detail",
                        sourceId = detail.id,
                        sourceLineId = detail.id,
                        occurredAt = now,
                        idempotencyKey = "${command.idempotencyKey}:inventory:${detail.id}",
                        createdByUserId = purchaser.id,
                        memo = if (isReturn) normalize(line.command.returnMemo) else null,
                    ),
                ).id
            }
        }
        val previousPayable = payable.currentPayableAmountCache
        val currentPayable = previousPayable + net
        val sequence = (
            payableLedgerRepository
                .findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
                    command.actor.tenantId,
                    payable.id,
                )?.ledgerSequenceNo ?: 0L
            ) + 1L
        jpaInsertRepository.insert(
            SupplierPayableLedgerEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                supplierPayableAccountId = payable.id,
                ledgerSequenceNo = sequence,
                effectiveBusinessDate = transactionDate,
                entryType = PURCHASE_ENTRY,
                amountDelta = net,
                balanceAfter = currentPayable,
                sourcePurchaseTransactionId = transaction.id,
                sourceSupplierPaymentId = null,
                reversalOfSupplierPayableLedgerId = null,
                idempotencyKey = "${command.idempotencyKey}:payable",
                createdByUserId = purchaser.id,
                createdAt = now,
                remark = "현장 직접매입: 매입 ${gross.toPlainString()}, 반품 ${returns.toPlainString()}",
            ),
        )
        payable.currentPayableAmountCache = currentPayable
        payable.updatedAt = now
        val statement = statementService.createFinalDirectStatement(
            transaction = transaction,
            details = details,
            previousPayable = previousPayable,
            currentPayable = currentPayable,
            issuedBy = purchaser.id,
        )
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = purchaser.id,
                action = ACTION_COMPLETE,
                entityType = "purchase_transaction_header",
                entityId = transaction.id,
                idempotencyKey = command.idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = transaction.id,
                metadata = mapOf(
                    "purchase_channel" to CAR_RECEIPT,
                    "trade_statement_id" to statement.id.toString(),
                    "gross_purchase_amount" to gross.toPlainString(),
                    "return_amount" to returns.toPlainString(),
                ),
            ),
        )
        return mapper.toDto(transaction).copy(details = details.map(mapper::toDto))
    }

    private fun calculateLines(
        command: CompleteDirectPurchaseCommandDto,
        transactionDate: LocalDate,
    ): List<CalculatedLine> {
        val variants = variantRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            command.lines.map { it.productVariantId },
        ).associateBy { it.id }
        val supplierProducts = supplierProductRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            command.lines.map { it.supplierProductId },
        ).associateBy { it.id }
        val packs = packUnitRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            command.lines.map { it.packUnitId },
        ).associateBy { it.id }
        val purchaseProductIds = command.lines
            .filter { it.lineAction == PURCHASE }
            .map { line ->
                variants[line.productVariantId]?.productId
                    ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            }.distinct()
        val dispatchPrices = productPriceRepository.findAllEffectivePrices(
            command.actor.tenantId,
            purchaseProductIds,
            transactionDate,
            DISPATCH_PRICE_TYPE,
        ).associateBy { it.productId }
        if (dispatchPrices.size != purchaseProductIds.size) {
            throw BusinessException(ErrorCode.PURCHASE_REQUEST_PRICE_NOT_AVAILABLE)
        }
        val supplierPrices = supplierProducts.keys.chunked(100).flatMap {
            supplierPriceRepository.findAllEffectivePrices(command.actor.tenantId, it, transactionDate)
        }.groupBy { it.supplierProductMappingId }.mapValues { (_, prices) -> prices.maxBy { it.effectiveFrom } }
        return command.lines.map { line ->
            val variant = variants[line.productVariantId]
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val supplierProduct = supplierProducts[line.supplierProductId]
                ?.takeIf {
                    it.active &&
                        it.supplierId == command.supplierId &&
                        it.productId == variant.productId
                } ?: throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
            val pack = packs[line.packUnitId]
                ?.takeIf {
                    it.active &&
                        it.purchaseEnabled &&
                        it.productVariantId == line.productVariantId
                } ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
            val supplierPrice = supplierPrices[supplierProduct.id]
            val unitPrice = line.purchaseBaseUnitPrice
                ?: supplierPrice?.purchaseBaseUnitPrice
                ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_PRICE_NOT_AVAILABLE)
            if (unitPrice <= BigDecimal.ZERO) {
                throw BusinessException(ErrorCode.VALIDATION_FAILED)
            }
            val baseQuantity = inventoryQuantity(line.quantity.toLong() * pack.conversionQuantity)
            val amount = unitPrice.multiply(baseQuantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            val dispatchPrice = if (line.lineAction == PURCHASE) {
                dispatchPrices[variant.productId]
                    ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_PRICE_NOT_AVAILABLE)
            } else {
                null
            }
            CalculatedLine(
                command = line,
                action = line.lineAction,
                conversionQuantity = pack.conversionQuantity,
                unitCode = pack.unitCode,
                baseQuantity = baseQuantity,
                unitPrice = unitPrice,
                amount = amount,
                supplierProductPriceId = supplierPrice?.id,
                dispatchProductPriceId = dispatchPrice?.id,
                dispatchUnitPrice = dispatchPrice?.dispatchUnitPrice,
            )
        }
    }

    private fun detailedDto(tenantId: UUID, transactionId: UUID): PurchaseTransactionDto {
        val header = headerRepository.findByTenantIdAndId(tenantId, transactionId)
            ?: throw BusinessException(ErrorCode.PURCHASE_TRANSACTION_NOT_FOUND)
        val details = detailRepository.findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
            tenantId,
            transactionId,
        )
        return mapper.toDto(header).copy(details = details.map(mapper::toDto))
    }

    private fun findAuthorized(
        actor: ActorDto,
        transactionId: UUID,
    ): PurchaseTransactionHeaderEntity = headerRepository
        .findByTenantIdAndIdAndPurchaseTypeAndPurchaserUserIdAndPurchaseRequestHeaderIdIsNull(
            actor.tenantId,
            transactionId,
            CAR_RECEIPT,
            actor.userId,
        ) ?: throw BusinessException(ErrorCode.PURCHASE_TRANSACTION_NOT_FOUND)

    private fun validateLines(lines: List<DirectPurchaseLineCommandDto>) {
        val duplicates = lines.groupingBy { it.productVariantId }.eachCount().any { it.value > 1 }
        val invalid = lines.any { line ->
                line.lineAction !in LINE_ACTIONS ||
                line.quantity <= 0 ||
                line.quantity > MAX_QUANTITY ||
                (line.purchaseBaseUnitPrice != null && line.purchaseBaseUnitPrice <= BigDecimal.ZERO) ||
                (line.lineAction == RETURN && line.returnReasonCode.isNullOrBlank()) ||
                (line.lineAction == PURCHASE && (
                    line.returnReasonCode != null || line.returnMemo != null
                    ))
        }
        if (
            lines.isEmpty() ||
            lines.size > MAX_LINES ||
            duplicates ||
            invalid ||
            lines.none { it.lineAction == PURCHASE }
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun canonicalLines(lines: List<DirectPurchaseLineCommandDto>): String = lines
        .mapIndexed { index, line ->
            listOf(
                index,
                line.supplierProductId,
                line.productVariantId,
                line.packUnitId,
                line.quantity,
                line.purchaseBaseUnitPrice?.stripTrailingZeros()?.toPlainString().orEmpty(),
                line.lineAction,
                normalize(line.returnReasonCode).orEmpty(),
                normalize(line.returnMemo).orEmpty(),
            ).joinToString(":")
        }.joinToString(";")

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun normalize(value: String?): String? = value?.trim()?.takeIf(String::isNotBlank)

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private data class CalculatedLine(
        val command: DirectPurchaseLineCommandDto,
        val action: String,
        val conversionQuantity: Int,
        val unitCode: String,
        val baseQuantity: Int,
        val unitPrice: BigDecimal,
        val amount: BigDecimal,
        val supplierProductPriceId: UUID?,
        val dispatchProductPriceId: UUID?,
        val dispatchUnitPrice: BigDecimal?,
    )

    private companion object {
        val ZERO: BigDecimal = BigDecimal.ZERO.setScale(0)
        val ZERO_COST: BigDecimal = BigDecimal.ZERO.setScale(InventoryService.COST_SCALE)
        const val ACTIVE = "active"
        const val POSTED = "posted"
        const val CAR_RECEIPT = "car_receipt"
        const val PURCHASE = "purchase"
        const val RETURN = "return"
        const val PURCHASE_ENTRY = "purchase"
        const val DISPATCH_PRICE_TYPE = "dispatch"
        const val MAX_LINES = 200
        const val MAX_QUANTITY = 1_000_000
        val LINE_ACTIONS = setOf(PURCHASE, RETURN)
        val ACTION_COMPLETE = BusinessAuditAction.PURCHASE_DIRECT_COMPLETED.code
    }
}
