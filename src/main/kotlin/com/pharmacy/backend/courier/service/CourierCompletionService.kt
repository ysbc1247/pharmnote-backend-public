package com.pharmacy.backend.courier.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.supply.service.InternalSupplySettlementService
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.entity.ProductPriceEntity
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.courier.dto.CompleteCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CompleteCourierRequestLineCommandDto
import com.pharmacy.backend.courier.dto.CourierCompletionDto
import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity
import com.pharmacy.backend.courier.entity.CourierShipmentDetailEntity
import com.pharmacy.backend.courier.entity.CourierShipmentHeaderEntity
import com.pharmacy.backend.courier.repository.CourierRequestDetailRepository
import com.pharmacy.backend.courier.repository.CourierRequestHeaderRepository
import com.pharmacy.backend.courier.repository.CourierShipmentDetailRepository
import com.pharmacy.backend.courier.repository.CourierShipmentHeaderRepository
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.order.entity.OrderRequestEntity
import com.pharmacy.backend.order.repository.OrderRequestRepository
import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import com.pharmacy.backend.purchase.repository.PurchaseTransactionHeaderRepository
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.purchaserequest.service.CourierTradeStatementService
import com.pharmacy.backend.receivable.dto.ReceivableEntryCommandDto
import com.pharmacy.backend.receivable.service.ReceivableService
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.entity.SalesTransactionHeaderEntity
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import com.pharmacy.backend.supply.entity.InternalSupplyDetailEntity
import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import com.pharmacy.backend.supply.repository.InternalSupplyDetailRepository
import com.pharmacy.backend.supply.repository.InternalSupplyHeaderRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CourierCompletionService(
    private val auditEventRepository: AuditEventRepository,
    private val appUserRepository: AppUserRepository,
    private val internalSupplySettlementService: InternalSupplySettlementService,
    private val completionPricingService: CourierCompletionPricingService,
    private val jpaInsertRepository: JpaInsertRepository,
    private val courierRequestHeaderRepository: CourierRequestHeaderRepository,
    private val courierRequestDetailRepository: CourierRequestDetailRepository,
    private val courierShipmentHeaderRepository: CourierShipmentHeaderRepository,
    private val courierShipmentDetailRepository: CourierShipmentDetailRepository,
    private val purchaseTransactionHeaderRepository: PurchaseTransactionHeaderRepository,
    private val internalSupplyHeaderRepository: InternalSupplyHeaderRepository,
    private val internalSupplyDetailRepository: InternalSupplyDetailRepository,
    private val supplierPayableAccountRepository: SupplierPayableAccountRepository,
    private val supplierPayableLedgerRepository: SupplierPayableLedgerRepository,
    private val courierTradeStatementService: CourierTradeStatementService,
    private val salesTransactionHeaderRepository: SalesTransactionHeaderRepository,
    private val orderRequestRepository: OrderRequestRepository,
    private val salesTransactionDetailRepository: com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository,
    private val supplierRepository: SupplierRepository,
    private val packUnitRepository: PackUnitRepository,
    private val inventoryService: InventoryService,
    private val receivableService: ReceivableService,
    private val tenantService: TenantService,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
    private val orderExecutionService: com.pharmacy.backend.order.service.OrderExecutionService,
) {

    @Transactional
    fun complete(command: CompleteCourierRequestCommandDto): CourierCompletionDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.SUPPLIER_ROLE,
            AuthorizationService.ADMIN_ROLE,
        )
        validateCommand(command)
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, "courier.complete", command.idempotencyKey)
        courierShipmentHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { shipment ->
            val replayRequest = courierRequestHeaderRepository.findByTenantIdAndId(
                command.actor.tenantId,
                shipment.courierRequestId,
            ) ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
            authorizeCompletion(command, replayRequest)
            val persistedLines = courierShipmentDetailRepository
                .findAllByTenantIdAndCourierShipmentIdOrderByCreatedAt(
                    command.actor.tenantId,
                    shipment.id,
                )
                .associateBy { it.courierRequestDetailId }
            val replayLines = command.lines.associateBy { it.courierRequestDetailId }
            if (
                shipment.courierRequestId != command.courierRequestId ||
                shipment.processedByUserId != command.actor.userId ||
                auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
                    command.actor.tenantId, BusinessAuditAction.COURIER_REQUEST_COMPLETED.code, command.idempotencyKey,
                )?.payloadHash != completionHash(command) ||
                replayRequest.shippingFee?.compareTo(command.shippingFee) != 0 ||
                shipment.supplierStatementNumber != supplierStatementNumber(
                    command.courierRequestId,
                    command.supplierStatementNumber,
                ) ||
                persistedLines.keys != replayLines.keys ||
                persistedLines.any { (detailId, persisted) ->
                    val replay = replayLines.getValue(detailId)
                    persisted.shippedQuantity != replay.shippedQuantity ||
                        persisted.shortageQuantity != replay.shortageQuantity
                }
            ) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return existingResult(command.actor.tenantId, shipment)
        }
        val request = courierRequestHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.courierRequestId,
        ) ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizeCompletion(command, request)
        val supplier = request.supplierId?.let { supplierId ->
            supplierRepository.findByTenantIdAndId(command.actor.tenantId, supplierId)
                ?.takeIf { it.status == ACTIVE }
                ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        }
        courierShipmentHeaderRepository.findByTenantIdAndCourierRequestId(
            command.actor.tenantId,
            request.id,
        )?.let { throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT) }
        if (request.status !in COMPLETABLE_REQUEST_STATUSES) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val requestDetails = courierRequestDetailRepository
            .findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
                command.actor.tenantId,
                request.id,
            )
        if (requestDetails.any(CourierPriceProvenance::requiresRefresh)) {
            throw BusinessException(ErrorCode.COURIER_PRICE_PROVENANCE_REQUIRED)
        }
        val linesById = command.lines.associateBy { it.courierRequestDetailId }
        if (
            linesById.size != command.lines.size ||
            linesById.keys != requestDetails.map { it.id }.toSet()
        ) {
            throw BusinessException(ErrorCode.COURIER_REQUEST_LINE_NOT_FOUND)
        }
        requestDetails.forEach { detail ->
            validateLine(detail, linesById.getValue(detail.id))
        }
        val now = clock.instant()
        val businessDate = now.atZone(
            ZoneId.of(tenantService.getActiveTenant(command.actor.tenantId).timezone),
        ).toLocalDate()
        val pricing = completionPricingService.load(command.actor.tenantId, requestDetails, businessDate)
        val variantsById = pricing.variants
        val dispatchPricesByProductId = pricing.dispatch
        val effectivePurchasePrices = pricing.purchase
        val adjustedPurchasePricesByDetailId = pricing.adjustedPurchase
        val shipment = CourierShipmentHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            courierRequestId = request.id,
            supplierId = supplier?.id,
            processedByUserId = command.actor.userId,
            status = ALL_SHIPPED,
            completedAt = now,
            supplierStatementNumber = supplierStatementNumber(request.id, command.supplierStatementNumber),
            note = normalize(command.note),
            fulfillmentSourceType = request.fulfillmentSourceType,
            sourceStockLocationId = request.fulfillmentStockLocationId,
            idempotencyKey = command.idempotencyKey,
            createdAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(shipment)
        val shipmentDetails = requestDetails.map { requestDetail ->
            val line = linesById.getValue(requestDetail.id)
            val purchaseUnitPrice = if (
                line.shippedQuantity > 0 && request.fulfillmentSourceType == EXTERNAL_SUPPLIER
            ) {
                val mappingId = requestDetail.supplierProductMappingId
                    ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                val price = effectivePurchasePrices[mappingId]
                    ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                adjustedPurchasePricesByDetailId[requestDetail.id] ?: price.purchaseBaseUnitPrice
            } else {
                BigDecimal.ZERO
            }
            val purchaseAmount = purchaseUnitPrice
                .multiply(line.shippedQuantity.toBigDecimal()).setScale(0, java.math.RoundingMode.HALF_UP)
            val saleAmount = requestDetail.saleUnitPriceSnapshot
                .multiply(line.shippedQuantity.toBigDecimal()).setScale(0, java.math.RoundingMode.HALF_UP)
            requestDetail.shippedQuantity = line.shippedQuantity
            requestDetail.shortageQuantity = line.shortageQuantity
            requestDetail.purchaseUnitPriceSnapshot = purchaseUnitPrice
            requestDetail.status = SHIPPED
            requestDetail.resolvedAt = now
            requestDetail.resolvedByUserId = command.actor.userId
            requestDetail.updatedAt = now
            CourierShipmentDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                courierShipmentId = shipment.id,
                courierRequestDetailId = requestDetail.id,
                productVariantId = requestDetail.productVariantId,
                supplierProductMappingId = requestDetail.supplierProductMappingId,
                requestedQuantity = requestDetail.requestedQuantity,
                shippedQuantity = line.shippedQuantity,
                shortageQuantity = line.shortageQuantity,
                purchaseUnitPriceSnapshot = purchaseUnitPrice,
                saleUnitPriceSnapshot = requestDetail.saleUnitPriceSnapshot,
                purchaseAmount = purchaseAmount,
                saleAmount = saleAmount,
                createdAt = now,
            ).also(jpaInsertRepository::insert)
        }
        val hasShipment = shipmentDetails.any { it.shippedQuantity > 0 }
        val purchase = if (hasShipment && request.fulfillmentSourceType == EXTERNAL_SUPPLIER) {
            createPurchase(
                command,
                request.salesRepUserId,
                command.actor.userId,
                shipment,
                shipmentDetails,
                effectivePurchasePrices,
                now,
            )
        } else {
            null
        }
        val internalSupply = if (hasShipment && request.fulfillmentSourceType == TENANT_CENTRAL) {
            createCentralSupply(
                request = request,
                shipment = shipment,
                shipmentDetails = shipmentDetails,
                variantsById = variantsById,
                dispatchPricesByProductId = dispatchPricesByProductId,
                now = now,
                actorUserId = command.actor.userId,
            )
        } else {
            null
        }
        val payableLedger = purchase?.let {
            postSupplierPayable(
                purchase = purchase,
                responsibleUserId = request.salesRepUserId,
                createdByUserId = command.actor.userId,
                now = now,
                shippingFee = requireNotNull(command.shippingFee),
            )
        }
        val internalLedger = internalSupply?.let { supply ->
            val settlementAccount = internalSupplySettlementService.accountForUpdate(supply.tenantId, request.salesRepUserId, now)
            internalSupplySettlementService.append(
                header = supply,
                account = settlementAccount,
                amountDelta = supply.totalValue.add(requireNotNull(command.shippingFee)),
                entryType = "internal_supply_posting",
                actorUserId = command.actor.userId,
                idempotencyKey = "courier:${shipment.id}",
                remark = command.note,
                occurredAt = now,
                shippingFee = command.shippingFee,
            ).also { supply.internalReceivableLedgerId = it.id }
        }
        val settlementLedger = payableLedger ?: internalLedger
            ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        request.goodsSettlementAmount = purchase?.totalAmount ?: internalSupply?.totalValue
        request.shippingFee = command.shippingFee
        request.representativeSettlementTotal = settlementLedger.amountDelta
        request.representativeBalanceAfter = settlementLedger.balanceAfter
        request.shippingFeeConfirmedAt = now
        request.shippingFeeConfirmedByUserId = command.actor.userId
        val sale = if (hasShipment) {
            createSale(
                request.accountId,
                request.salesRepUserId,
                command.actor.userId,
                shipment,
                shipmentDetails,
                requestDetails.associateBy { it.id },
                variantsById.mapValues { it.value.productId },
                dispatchPricesByProductId.mapValues { it.value.dispatchUnitPrice },
                internalSupply?.let { supply ->
                    internalSupplyDetailRepository
                        .findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
                            supply.tenantId,
                            supply.id,
                        ).associateBy { it.productVariantId }
                }.orEmpty(),
                now,
            )
        } else {
            null
        }
        val postedSaleDetails = sale?.let { salesTransactionDetailRepository.findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(command.actor.tenantId, it.id) }.orEmpty()
        val requestDetailByShipment = shipmentDetails.associate { it.id to it.courierRequestDetailId }
        orderExecutionService.fulfillCourier(command.actor.tenantId, request.accountId, requestDetails,
            postedSaleDetails.mapNotNull { detail -> requestDetailByShipment[detail.sourceCourierShipmentDetailId]?.let { it to detail } }.toMap())
        val receivable = if (sale != null && sale.totalAmount.compareTo(BigDecimal.ZERO) > 0) {
            receivableService.applyEntry(
                ReceivableEntryCommandDto(
                    tenantId = command.actor.tenantId,
                    accountId = request.accountId,
                    salesTransactionId = sale.id,
                    paymentId = null,
                    entryType = ReceivableService.SALE,
                    signedAmount = sale.totalAmount,
                    occurredAt = now,
                    idempotencyKey = "courier:${shipment.id}:receivable",
                    note = command.note,
                    createdByUserId = command.actor.userId,
                ),
            )
        } else {
            null
        }
        if (purchase != null && sale != null && payableLedger != null) {
            courierTradeStatementService.createExternalCourierStatements(
                purchase = purchase,
                sale = sale,
                request = request,
                payableLedger = payableLedger,
                issuedByUserId = command.actor.userId,
                issuedAt = now,
            )
            shipment.statementPrintedAt = now
        } else if (internalSupply != null && sale != null) {
            courierTradeStatementService.createCentralCourierStatements(
                internalSupply = internalSupply,
                settlementLedger = requireNotNull(internalLedger),
                sale = sale,
                request = request,
                issuedByUserId = command.actor.userId,
                issuedAt = now,
            )
            shipment.statementPrintedAt = now
        }
        request.status = COMPLETED
        request.completionResult = ALL_SHIPPED
        request.completedAt = now
        request.completedByUserId = command.actor.userId
        request.updatedByUserId = command.actor.userId
        request.updatedAt = now
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.COURIER_REQUEST_COMPLETED.code,
                entityType = "courier_request_header",
                entityId = request.id,
                idempotencyKey = command.idempotencyKey,
                payloadHash = completionHash(command),
            ),
        )
        return CourierCompletionDto(
            courierRequestId = request.id,
            courierShipmentId = shipment.id,
            purchaseTransactionId = purchase?.id,
            internalSupplyId = internalSupply?.id,
            salesTransactionId = sale?.id,
            receivableLedgerId = receivable?.id,
            receivableBalanceAfter = receivable?.balanceAfter,
            shortageOrderRequestIds = emptyList(),
            goodsSettlementAmount = request.goodsSettlementAmount,
            shippingFee = request.shippingFee,
            representativeSettlementTotal = request.representativeSettlementTotal,
            representativeBalanceAfter = request.representativeBalanceAfter,
            shippingFeeConfirmedAt = request.shippingFeeConfirmedAt,
            shippingFeeConfirmedByUserId = request.shippingFeeConfirmedByUserId,
            shippingFeeConfirmedByUserName = request.shippingFeeConfirmedByUserId?.let { appUserRepository.findByTenantIdAndId(request.tenantId, it)?.displayName },
            shippingFeeConfirmed = request.shippingFeeConfirmed,
        )
    }

    private fun createPurchase(
        command: CompleteCourierRequestCommandDto,
        salesRepUserId: UUID,
        actorUserId: UUID,
        shipment: CourierShipmentHeaderEntity,
        shipmentDetails: List<CourierShipmentDetailEntity>,
        purchasePricesBySupplierProductId: Map<UUID, com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity>,
        now: java.time.Instant,
    ): PurchaseTransactionHeaderEntity {
        val total = shipmentDetails.fold(BigDecimal.ZERO) { sum, detail ->
            sum.add(detail.purchaseAmount)
        }
        val transactionDate = shipment.completedAt.atZone(
            ZoneId.of(tenantService.getActiveTenant(command.actor.tenantId).timezone),
        ).toLocalDate()
        val header = PurchaseTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            supplierId = requireNotNull(shipment.supplierId),
            stockLocationId = null,
            courierShipmentId = shipment.id,
            originalTransactionId = null,
            purchaserUserId = salesRepUserId,
            status = POSTED,
            purchaseType = COURIER_DIRECT,
            transactionDate = transactionDate,
            totalAmount = total,
            purchaseSupplyAmount = InclusiveWonTax.split(total).supply,
            purchaseVatAmount = InclusiveWonTax.split(total).vat,
            postedAt = shipment.completedAt,
            postedByUserId = command.actor.userId,
            idempotencyKey = "courier:${shipment.id}:purchase",
            note = normalize(command.note),
            createdAt = now,
            updatedAt = now,
            entityVersion = 1,
        )
        jpaInsertRepository.insert(header)
        val packUnitsByVariantId = packUnitRepository
            .findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
                header.tenantId,
                shipmentDetails.map { it.productVariantId },
            ).groupBy { it.productVariantId }
        shipmentDetails.filter { it.shippedQuantity > 0 }.forEach { detail ->
            val packUnit = packUnitsByVariantId[detail.productVariantId]
                .orEmpty()
                .filter { it.active && it.purchaseEnabled }
                .filter { detail.shippedQuantity % it.conversionQuantity == 0 }
                .maxWithOrNull(
                    compareBy<com.pharmacy.backend.catalog.entity.PackUnitEntity> {
                        it.defaultPurchase
                    }.thenBy { it.conversionQuantity },
                )
                ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
            val mappingId = detail.supplierProductMappingId
                ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            val purchasePrice = purchasePricesBySupplierProductId[mappingId]
                ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            jpaInsertRepository.insert(
                PurchaseTransactionDetailEntity(
                    id = UUID.randomUUID(),
                    tenantId = header.tenantId,
                    purchaseTransactionId = header.id,
                    productVariantId = detail.productVariantId,
                    supplierProductMappingId = mappingId,
                    packUnitId = packUnit.id,
                    packCount = detail.shippedQuantity / packUnit.conversionQuantity,
                    conversionQuantitySnapshot = packUnit.conversionQuantity,
                    purchasedBaseQuantity = detail.shippedQuantity,
                    bonusBaseQuantity = 0,
                    bonusPackUnitId = null,
                    bonusPackCount = 0,
                    bonusConversionQuantitySnapshot = null,
                    totalReceivedBaseQuantity = detail.shippedQuantity,
                    purchaseBaseUnitPriceSnapshot = detail.purchaseUnitPriceSnapshot,
                    purchaseAmount = detail.purchaseAmount,
                    effectiveUnitCost = detail.purchaseUnitPriceSnapshot.setScale(
                        COST_SCALE,
                        RoundingMode.HALF_UP,
                    ),
                    createdAt = now,
                    chargeableUnitCodeSnapshot = packUnit.unitCode,
                    supplierProductPriceId = purchasePrice.id,
                    courierRequestDetailId = detail.courierRequestDetailId,
                ),
            )
        }
        return header
    }

    private fun createCentralSupply(
        request: com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity,
        shipment: CourierShipmentHeaderEntity,
        shipmentDetails: List<CourierShipmentDetailEntity>,
        variantsById: Map<UUID, com.pharmacy.backend.catalog.entity.ProductVariantEntity>,
        dispatchPricesByProductId: Map<UUID, ProductPriceEntity>,
        now: java.time.Instant,
        actorUserId: UUID,
    ): InternalSupplyHeaderEntity {
        val sourceLocationId = request.fulfillmentStockLocationId
            ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val transactionDate = shipment.completedAt.atZone(
            ZoneId.of(tenantService.getActiveTenant(request.tenantId).timezone),
        ).toLocalDate()
        val header = InternalSupplyHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = request.tenantId,
            fromStockLocationId = sourceLocationId,
            toStockLocationId = null,
            originalTransactionId = null,
            status = POSTED,
            supplyDate = transactionDate,
            totalValue = BigDecimal.ZERO,
            postedAt = now,
            postedByUserId = actorUserId,
            receivedAt = null,
            receivedByUserId = null,
            receiptIdempotencyKey = null,
            idempotencyKey = "courier:${shipment.id}:internal-supply",
            note = shipment.note,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            supplyChannel = ACCOUNT_DIRECT_COURIER,
            sourceCourierShipmentId = shipment.id,
            salesRepUserId = request.salesRepUserId,
            destinationAccountId = request.accountId,
        )
        jpaInsertRepository.insert(header)
        val details = shipmentDetails.filter { it.shippedQuantity > 0 }.sortedBy { it.productVariantId.toString() }.map { shipmentDetail ->
            val variant = variantsById[shipmentDetail.productVariantId]
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val balance = inventoryService.getBalanceForUpdate(
                request.tenantId,
                sourceLocationId,
                shipmentDetail.productVariantId,
            )
            if (balance.quantity < shipmentDetail.shippedQuantity) {
                throw BusinessException(ErrorCode.INSUFFICIENT_STOCK)
            }
            val productPrice = dispatchPricesByProductId[variant.productId]
                ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            val dispatchPrice = productPrice.dispatchUnitPrice
            val amount = dispatchPrice.multiply(shipmentDetail.shippedQuantity.toBigDecimal()).setScale(0, java.math.RoundingMode.HALF_UP)
                .setScale(0, RoundingMode.HALF_UP)
            val detail = InternalSupplyDetailEntity(
                id = UUID.randomUUID(),
                tenantId = request.tenantId,
                internalSupplyId = header.id,
                productVariantId = shipmentDetail.productVariantId,
                quantity = shipmentDetail.shippedQuantity,
                unitCostSnapshot = balance.averageUnitCost,
                dispatchUnitPriceSnapshot = dispatchPrice,
                amount = amount,
                createdAt = now,
                productPriceId = productPrice.id,
            )
            detail.sourceInventoryMovementId = inventoryService.applyMovement(
                InventoryMovementCommandDto(
                    tenantId = request.tenantId,
                    stockLocationId = sourceLocationId,
                    productVariantId = shipmentDetail.productVariantId,
                    movementType = InventoryService.SALE_OUT,
                    signedQuantity = -shipmentDetail.shippedQuantity,
                    unitCostSnapshot = balance.averageUnitCost,
                    sourceType = "internal_supply",
                    sourceId = header.id,
                    sourceLineId = detail.id,
                    occurredAt = now,
                    idempotencyKey = "courier:${shipment.id}:central-out:${detail.id}",
                    createdByUserId = actorUserId,
                ),
            ).id
            jpaInsertRepository.insert(detail)
            detail
        }
        header.totalValue = details.fold(BigDecimal.ZERO) { total, detail -> total.add(detail.amount) }
        return header
    }

    private fun postSupplierPayable(
        purchase: PurchaseTransactionHeaderEntity,
        responsibleUserId: UUID,
        createdByUserId: UUID,
        now: java.time.Instant,
        shippingFee: BigDecimal,
    ): SupplierPayableLedgerEntity {
        val idempotencyKey = "courier:${purchase.courierShipmentId}:payable"
        supplierPayableLedgerRepository.findByTenantIdAndIdempotencyKey(
            purchase.tenantId,
            idempotencyKey,
        )?.let { return it }
        appUserRepository.findForUpdateByTenantIdAndId(purchase.tenantId, responsibleUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val account = supplierPayableAccountRepository.findForUpdateBySupplierAndResponsibleUser(
            purchase.tenantId,
            purchase.supplierId,
            responsibleUserId,
        ) ?: SupplierPayableAccountEntity(
            id = UUID.randomUUID(),
            tenantId = purchase.tenantId,
            supplierId = purchase.supplierId,
            responsibleUserId = responsibleUserId,
            currentPayableAmountCache = BigDecimal.ZERO,
            payableVersion = 0,
            active = true,
            createdAt = now,
            updatedAt = now,
        ).also(jpaInsertRepository::insert)
        if (!account.active) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val previous = account.currentPayableAmountCache
        val settlementTotal = purchase.totalAmount.add(shippingFee)
        val current = previous.add(settlementTotal)
        val sequence = (
            supplierPayableLedgerRepository
                .findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
                    purchase.tenantId,
                    account.id,
                )?.ledgerSequenceNo ?: 0L
            ) + 1L
        val ledger = SupplierPayableLedgerEntity(
            id = UUID.randomUUID(),
            tenantId = purchase.tenantId,
            supplierPayableAccountId = account.id,
            ledgerSequenceNo = sequence,
            effectiveBusinessDate = purchase.transactionDate,
            entryType = "purchase",
            amountDelta = settlementTotal,
            goodsSettlementAmount = purchase.totalAmount,
            shippingFee = shippingFee,
            balanceAfter = current,
            sourcePurchaseTransactionId = purchase.id,
            sourceSupplierPaymentId = null,
            reversalOfSupplierPayableLedgerId = null,
            idempotencyKey = idempotencyKey,
            createdByUserId = createdByUserId,
            createdAt = now,
            remark = "외부 매입처 택배 매입",
        )
        jpaInsertRepository.insert(ledger)
        account.currentPayableAmountCache = current
        account.updatedAt = now
        return ledger
    }

    private fun createSale(
        accountId: UUID,
        salesRepUserId: UUID,
        actorUserId: UUID,
        shipment: CourierShipmentHeaderEntity,
        shipmentDetails: List<CourierShipmentDetailEntity>,
        requestDetailsById: Map<UUID, CourierRequestDetailEntity>,
        productIdByVariantId: Map<UUID, UUID>,
        dispatchPriceByProductId: Map<UUID, BigDecimal>,
        internalSupplyByVariantId: Map<UUID, InternalSupplyDetailEntity>,
        now: java.time.Instant,
    ): SalesTransactionHeaderEntity {
        val total = shipmentDetails.fold(BigDecimal.ZERO) { sum, detail ->
            sum.add(detail.saleAmount)
        }
        val header = SalesTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = shipment.tenantId,
            accountId = accountId,
            salesRepUserId = salesRepUserId,
            visitSessionId = null,
            courierShipmentId = shipment.id,
            originalTransactionId = null,
            transactionType = SALE,
            status = POSTED,
            transactionAt = shipment.completedAt.atZone(ZoneId.of(tenantService.getActiveTenant(shipment.tenantId).timezone))
                .toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
            subtotalAmount = total,
            discountAmount = BigDecimal.ZERO,
            totalAmount = total,
            signatureStorageKey = null,
            signatureSha256 = null,
            postedAt = shipment.completedAt,
            idempotencyKey = "courier:${shipment.id}:sale",
            note = shipment.note,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            createdByUserId = actorUserId,
            postedByUserId = actorUserId,
        )
        jpaInsertRepository.insert(header)
        shipmentDetails.filter { it.shippedQuantity > 0 }.forEach { detail ->
            val requestDetail = requestDetailsById.getValue(detail.courierRequestDetailId)
            val internalSupplyDetail = internalSupplyByVariantId[detail.productVariantId]
            val companyCostUnit = internalSupplyDetail?.unitCostSnapshot
                ?: detail.purchaseUnitPriceSnapshot
            val dispatchUnitPrice = dispatchPriceByProductId.getValue(
                productIdByVariantId.getValue(detail.productVariantId),
            )
            jpaInsertRepository.insert(
                SalesTransactionDetailEntity(
                    id = UUID.randomUUID(),
                    tenantId = header.tenantId,
                    salesTransactionId = header.id,
                    productVariantId = detail.productVariantId,
                    lineType = SALE,
                    quantity = detail.shippedQuantity,
                    unitPriceSnapshot = detail.saleUnitPriceSnapshot,
                    amount = detail.saleAmount,
                    unitCostSnapshot = companyCostUnit.setScale(
                        COST_SCALE,
                        RoundingMode.HALF_UP,
                    ),
                    dispatchUnitPriceSnapshot = dispatchUnitPrice,
                    costAmount = companyCostUnit.multiply(detail.shippedQuantity.toBigDecimal())
                        .setScale(0, RoundingMode.HALF_UP),
                    createdAt = now,
                    sourceCourierShipmentDetailId = detail.id,
                    purchaseUnitPriceSnapshot = detail.purchaseUnitPriceSnapshot,
                    defaultSalePriceSnapshot = detail.saleUnitPriceSnapshot,
                    recommendedSaleUnitPriceSnapshot = requestDetail.recommendedSalePrice,
                    priceSourceType = requestDetail.recommendedPriceSourceType,
                    priceSourceId = requestDetail.recommendedPriceSourceId,
                    priceReferenceDate = requireNotNull(requestDetail.recommendedPriceReferenceDate),
                    priceOverrideReason = requestDetail.priceChangeReason,
                    priceOverriddenByUserId = requestDetail.priceOverriddenByUserId,
                    priceOverriddenAt = requestDetail.priceOverriddenAt,
                ),
            )
        }
        return header
    }

    private fun existingResult(
        tenantId: UUID,
        shipment: CourierShipmentHeaderEntity,
    ): CourierCompletionDto {
        val request = courierRequestHeaderRepository.findByTenantIdAndId(tenantId, shipment.courierRequestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        val purchase = purchaseTransactionHeaderRepository
            .findByTenantIdAndCourierShipmentId(tenantId, shipment.id)
        val internalSupply = internalSupplyHeaderRepository
            .findByTenantIdAndSourceCourierShipmentId(tenantId, shipment.id)
        val sale = salesTransactionHeaderRepository
            .findByTenantIdAndCourierShipmentId(tenantId, shipment.id)
        val receivable = sale?.let { receivableService.findSaleEntryBySalesTransaction(tenantId, it.id) }
        return CourierCompletionDto(
            courierRequestId = shipment.courierRequestId,
            courierShipmentId = shipment.id,
            purchaseTransactionId = purchase?.id,
            internalSupplyId = internalSupply?.id,
            salesTransactionId = sale?.id,
            receivableLedgerId = receivable?.id,
            receivableBalanceAfter = receivable?.balanceAfter,
            shortageOrderRequestIds = emptyList(),
            goodsSettlementAmount = request.goodsSettlementAmount,
            shippingFee = request.shippingFee,
            representativeSettlementTotal = request.representativeSettlementTotal,
            representativeBalanceAfter = request.representativeBalanceAfter,
            shippingFeeConfirmedAt = request.shippingFeeConfirmedAt,
            shippingFeeConfirmedByUserId = request.shippingFeeConfirmedByUserId,
            shippingFeeConfirmedByUserName = request.shippingFeeConfirmedByUserId?.let { appUserRepository.findByTenantIdAndId(request.tenantId, it)?.displayName },
            shippingFeeConfirmed = request.shippingFeeConfirmed,
        )
    }

    private fun completionHash(command: CompleteCourierRequestCommandDto): String {
        val parts = listOf(command.actor.userId.toString(), command.courierRequestId.toString(),
            supplierStatementNumber(command.courierRequestId, command.supplierStatementNumber), normalize(command.note).orEmpty(),
            command.shippingFee?.stripTrailingZeros()?.toPlainString().orEmpty()) +
            command.lines.sortedBy { it.courierRequestDetailId.toString() }.flatMap {
                listOf(it.courierRequestDetailId.toString(), it.shippedQuantity.toString(), it.shortageQuantity.toString())
            }
        val value = parts.joinToString("") { "${it.length}:$it" }
        return java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun validateCommand(command: CompleteCourierRequestCommandDto) {
        val fee = command.shippingFee
        if (fee == null || fee.signum() < 0 || fee > BigDecimal("999999999999") || fee.stripTrailingZeros().scale() > 0) {
            throw BusinessException(ErrorCode.COURIER_SHIPPING_FEE_REQUIRED)
        }
        if (
            command.idempotencyKey.isBlank() ||
            command.lines.isEmpty() ||
            command.lines.size > MAX_LINES ||
            command.lines.any {
                it.shippedQuantity <= 0 ||
                    it.shortageQuantity != 0
            }
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun authorizeCompletion(
        command: CompleteCourierRequestCommandDto,
        request: com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity,
    ) {
        when (request.fulfillmentSourceType) {
            EXTERNAL_SUPPLIER -> {
                authorizationService.requireAnyRole(command.actor, AuthorizationService.SUPPLIER_ROLE)
                val supplierId = request.supplierId
                    ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                val scopedSupplier = supplierRepository.findByTenantIdAndSupplierUserId(
                    command.actor.tenantId,
                    command.actor.userId,
                )
                if (scopedSupplier?.id != supplierId || scopedSupplier.status != ACTIVE) {
                    throw BusinessException(ErrorCode.ACCESS_DENIED)
                }
            }
            TENANT_CENTRAL -> {
                authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
                if (request.supplierId != null || request.fulfillmentStockLocationId == null) {
                    throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                }
            }
            else -> throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun validateLine(
        request: CourierRequestDetailEntity,
        completion: CompleteCourierRequestLineCommandDto,
    ) {
        if (
            completion.shippedQuantity != request.requestedQuantity ||
            completion.shortageQuantity != 0
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun supplierStatementNumber(requestId: UUID, value: String?): String =
        normalize(value) ?: "CS-${requestId.toString().replace("-", "").take(12).uppercase()}"

    private companion object {
        const val ACTIVE = "active"
        const val EXTERNAL_SUPPLIER = "external_supplier"
        const val TENANT_CENTRAL = "tenant_central"
        const val ACCOUNT_DIRECT_COURIER = "account_direct_courier"
        const val POSTED = "posted"
        const val ALL_SHIPPED = "all_shipped"
        const val SHIPPED = "shipped"
        const val STOCK_SHORTAGE = "stock_shortage"
        const val COMPLETED = "completed"
        const val OPEN = "open"
        const val COURIER_DIRECT = "courier_direct"
        const val SALE = "sale"
        const val COST_SCALE = 4
        const val MAX_LINES = 100
        val COMPLETABLE_REQUEST_STATUSES = setOf("requested", "in_review")
    }
}
