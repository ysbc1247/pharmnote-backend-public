package com.pharmacy.backend.sales.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.account.service.RecommendedSalePriceService
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.receivable.dto.ReceivableEntryCommandDto
import com.pharmacy.backend.receivable.service.ReceivableService
import com.pharmacy.backend.purchaserequest.service.CourierTradeStatementService
import com.pharmacy.backend.returninspection.entity.ReturnInspectionEntity
import com.pharmacy.backend.returninspection.repository.ReturnInspectionRepository
import com.pharmacy.backend.sales.dto.CreateSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.ReverseSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.SalesLineCommandDto
import com.pharmacy.backend.sales.dto.SalesTransactionDto
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.entity.SalesTransactionHeaderEntity
import com.pharmacy.backend.sales.mapper.SalesEntityMapper
import com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SalesTransactionService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: AccountRepository,
    private val salesTransactionHeaderRepository: SalesTransactionHeaderRepository,
    private val salesTransactionDetailRepository: SalesTransactionDetailRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val returnInspectionRepository: ReturnInspectionRepository,
    private val inventoryService: InventoryService,
    private val receivableService: ReceivableService,
    private val salesEntityMapper: SalesEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val recommendedSalePriceService: RecommendedSalePriceService,
    private val courierTradeStatementService: CourierTradeStatementService,
    private val clock: Clock,
    private val orderExecutionService: com.pharmacy.backend.order.service.OrderExecutionService,
    private val linkedSalesReturnService: LinkedSalesReturnService,
    private val auditEventRepository: com.pharmacy.backend.audit.repository.AuditEventRepository,
    private val visitSessionDetailRepository: com.pharmacy.backend.visit.repository.VisitSessionDetailRepository,
    private val stockBalanceRepository: com.pharmacy.backend.inventory.repository.StockBalanceRepository,
) {

    @Transactional
    fun create(command: CreateSalesTransactionCommandDto): SalesTransactionDto {
        validate(command)
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.SALES_REP_ROLE,
        )
        val account = accountRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.accountId,
        ) ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(command.actor, account.ownerUserId)
        val lineActions = command.lines.map { canonicalLineAction(command, it) }
        val canonicalTransactionType = canonicalTransactionType(lineActions)
        val salesChannel = command.salesChannel ?: if (command.visitSessionId != null) VISIT else MANUAL
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, "sales.transaction", command.idempotencyKey)
        salesTransactionHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (
                existing.accountId != command.accountId ||
                existing.transactionType != canonicalTransactionType ||
                existing.salesChannel != salesChannel
            ) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            if (existing.salesChannel == VEHICLE_COURIER) {
                courierTradeStatementService.createVehicleCourierStatement(
                    existing,
                    existing.salesRepUserId,
                    existing.postedAt ?: existing.createdAt,
                )
            }
            return toDetailedDto(existing)
        }
        if (salesChannel == VEHICLE_COURIER) {
            com.pharmacy.backend.account.service.EffectiveAccountDelivery.resolve(account).requireComplete()
        }
        val originals = linkedSalesReturnService.originals(command.actor.tenantId, command.accountId,
            command.lines.mapNotNull { line -> line.originalSalesTransactionDetailId?.let {
                LinkedReturnRequest(it, line.productVariantId, line.quantity)
            } }, lock = true)
        command.lines.forEach { line -> line.originalSalesTransactionDetailId?.let {
            if (line.unitPrice.compareTo(originals.getValue(it).detail.unitPriceSnapshot) != 0) {
                throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            }
        } }
        val vehicleLocation = inventoryService.getVehicleLocation(command.actor)
        val inspectionLocation = if (RETURN in lineActions) {
            inventoryService.getLocationByType(
                command.actor.tenantId,
                InventoryService.INSPECTION_LOCATION,
            )
        } else {
            null
        }
        val variantsById = productVariantRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            command.lines.map { it.productVariantId },
        ).associateBy { it.id }
        if (variantsById.size != command.lines.map { it.productVariantId }.toSet().size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val stockByVariant = stockBalanceRepository.findAllForUpdate(command.actor.tenantId,
            vehicleLocation.id, variantsById.keys).associateBy { it.productVariantId }
        val productIds = variantsById.values.map { it.productId }.toSet()
        val recommendedPrices = if (salesChannel == VEHICLE_COURIER) {
            recommendedSalePriceService.resolve(
                command.actor.tenantId,
                command.accountId,
                productIds,
            )
        } else {
            emptyMap()
        }
        if (salesChannel == VEHICLE_COURIER) {
            command.lines.zip(lineActions).forEach { (line, action) ->
                if (action != SALE) return@forEach
                val productId = variantsById.getValue(line.productVariantId).productId
                val recommendation = recommendedPrices.getValue(productId)
                if (
                    line.unitPrice.compareTo(recommendation.recommendedPrice) != 0 &&
                    normalize(line.priceChangeReason) == null
                ) {
                    throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                }
            }
        }
        val transactionDate = command.transactionAt.atZone(
            ZoneId.of(tenantService.getActiveTenant(command.actor.tenantId).timezone),
        ).toLocalDate()
        val dispatchPricesByProductId = productPriceRepository.findAllEffectivePrices(
            command.actor.tenantId,
            productIds,
            transactionDate,
            DISPATCH_PRICE_TYPE,
        ).associateBy { it.productId }
        if (dispatchPricesByProductId.keys != productIds) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val returnCostsByVariantId = if (RETURN in lineActions) {
            salesTransactionDetailRepository.findRecentPostedSaleCosts(
                command.actor.tenantId,
                command.accountId,
                command.lines.map { it.productVariantId },
            ).associate { it.getProductVariantId() to it.getUnitCost() }
        } else {
            emptyMap()
        }
        val subtotal = command.lines.zip(lineActions).fold(BigDecimal.ZERO) { total, (line, action) ->
            if (action == SALE) {
                total.add(line.unitPrice.multiply(line.quantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP))
            } else {
                total
            }
        }
        val returnAmount = command.lines.zip(lineActions).fold(BigDecimal.ZERO) { total, (line, action) ->
            if (action == RETURN) {
                total.add(line.unitPrice.multiply(line.quantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP))
            } else {
                total
            }
        }
        if (subtotal >= BigDecimal("1000000000000000000") || returnAmount >= BigDecimal("1000000000000000000"))
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val totalAmount = subtotal.subtract(returnAmount)
        val now = clock.instant()
        val transaction = SalesTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            accountId = command.accountId,
            salesRepUserId = command.actor.userId,
            visitSessionId = command.visitSessionId,
            courierShipmentId = null,
            originalTransactionId = null,
            transactionType = canonicalTransactionType,
            status = POSTED,
            transactionAt = transactionDate.atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
            subtotalAmount = subtotal,
            discountAmount = returnAmount,
            totalAmount = totalAmount,
            signatureStorageKey = normalize(command.signatureStorageKey),
            signatureSha256 = normalize(command.signatureSha256),
            postedAt = now,
            idempotencyKey = command.idempotencyKey,
            note = normalize(command.note),
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            salesChannel = salesChannel,
            inventorySourceStockLocationId = vehicleLocation.id,
            deliveryMemo = normalize(command.deliveryMemo),
        )
        jpaInsertRepository.insert(transaction)
        val details = command.lines.zip(lineActions).map { (line, action) ->
            val balance = stockByVariant[line.productVariantId]
            val unitCost = if (action == RETURN) returnCostsByVariantId[line.productVariantId] ?: BigDecimal.ZERO
                else balance?.averageCompanyCost ?: throw BusinessException(ErrorCode.STOCK_BALANCE_NOT_FOUND)
            val unsignedAmount = line.unitPrice.multiply(line.quantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP)
            val signedAmount = when (action) {
                RETURN -> unsignedAmount.negate()
                SAMPLE -> BigDecimal.ZERO
                else -> unsignedAmount
            }
            val unsignedCostAmount = unitCost.multiply(line.quantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            val signedCostAmount = if (action == RETURN) unsignedCostAmount.negate() else unsignedCostAmount
            val dispatchUnitPrice = dispatchPricesByProductId.getValue(
                variantsById.getValue(line.productVariantId).productId,
            ).dispatchUnitPrice
            val recommended = recommendedPrices[
                variantsById.getValue(line.productVariantId).productId
            ]
            val frozen = line.frozenPrice
            val recommendationValue = frozen?.recommendedPrice ?: recommended?.recommendedPrice
            val priceOverridden = recommendationValue != null &&
                line.unitPrice.compareTo(recommendationValue) != 0
            val internalCost = balance?.averageInternalSupplyCost ?: dispatchUnitPrice
            val unsignedInternalSupplyAmount = internalCost
                .multiply(line.quantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            val signedInternalSupplyAmount = if (action == RETURN) {
                unsignedInternalSupplyAmount.negate()
            } else {
                unsignedInternalSupplyAmount
            }
            val detail = line.originalSalesTransactionDetailId?.let {
                linkedSalesReturnService.snapshot(originals.getValue(it), UUID.randomUUID(), transaction.id,
                    line.quantity, line.returnReasonCode, now, line.sourceVisitSessionDetailId)
            } ?: SalesTransactionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                salesTransactionId = transaction.id,
                productVariantId = line.productVariantId,
                lineType = action,
                quantity = line.quantity,
                unitPriceSnapshot = line.unitPrice,
                amount = signedAmount,
                unitCostSnapshot = unitCost,
                dispatchUnitPriceSnapshot = dispatchUnitPrice,
                costAmount = signedCostAmount,
                createdAt = now,
                sourceVisitSessionDetailId = line.sourceVisitSessionDetailId,
                internalSupplyCostUnitSnapshot = internalCost,
                internalSupplyAmount = signedInternalSupplyAmount,
                companyMarginAmount = signedInternalSupplyAmount.subtract(signedCostAmount),
                repMarginAmount = signedAmount.subtract(signedInternalSupplyAmount),
                totalMarginAmount = signedAmount.subtract(signedCostAmount),
                originalSalesTransactionDetailId = line.originalSalesTransactionDetailId,
                returnReasonCode = line.returnReasonCode,
                unlinkedReturnReason = line.unlinkedReturnReason,
                recommendedSaleUnitPriceSnapshot = recommendationValue ?: line.unitPrice,
                priceSourceType = frozen?.sourceType ?: recommended?.sourceType ?: MANUAL,
                priceSourceId = frozen?.sourceId ?: recommended?.sourceId,
                priceReferenceDate = frozen?.referenceDate ?: recommended?.referenceDate ?: transactionDate,
                priceOverrideReason = normalize(line.priceChangeReason).takeIf { priceOverridden },
                priceOverriddenByUserId = (frozen?.overriddenByUserId ?: command.actor.userId).takeIf { priceOverridden },
                priceOverriddenAt = (frozen?.overriddenAt ?: now).takeIf { priceOverridden },
            )
            jpaInsertRepository.insert(detail)
            when (action) {
                SALE -> detail.inventoryOutMovementId = applyInventory(
                    transaction,
                    detail,
                    vehicleLocation.id,
                    InventoryService.SALE_OUT,
                    -detail.quantity,
                    "${command.idempotencyKey}:inventory:${detail.id}",
                )
                SAMPLE -> detail.inventoryOutMovementId = applyInventory(
                    transaction,
                    detail,
                    vehicleLocation.id,
                    InventoryService.SAMPLE_OUT,
                    -detail.quantity,
                    "${command.idempotencyKey}:inventory:${detail.id}",
                )
                RETURN -> {
                    detail.inventoryOutMovementId = applyInventory(
                        transaction,
                        detail,
                        inspectionLocation!!.id,
                        InventoryService.RETURN_PENDING_IN,
                        detail.quantity,
                        "${command.idempotencyKey}:inventory:${detail.id}",
                    )
                    jpaInsertRepository.insert(
                        ReturnInspectionEntity(
                            id = UUID.randomUUID(),
                            tenantId = command.actor.tenantId,
                            salesTransactionDetailId = detail.id,
                            stockLocationId = inspectionLocation.id,
                            productVariantId = detail.productVariantId,
                            quantity = detail.quantity,
                            status = INSPECTION_PENDING,
                            inspectedByUserId = null,
                            inspectedAt = null,
                            reason = null,
                            createdAt = now,
                            updatedAt = now,
                            entityVersion = 0,
                            ownerUserId = transaction.salesRepUserId,
                            accountId = transaction.accountId,
                            returnUnitPrice = detail.unitPriceSnapshot,
                            companyCostUnitSnapshot = detail.unitCostSnapshot,
                            internalSupplyCostUnitSnapshot = detail.internalSupplyCostUnitSnapshot,
                        ),
                    )
                }
            }
            detail
        }
        val linkedVisitDetails = command.lines.mapNotNull { it.sourceVisitSessionDetailId }.let { ids ->
            if (ids.isEmpty()) emptyList() else visitSessionDetailRepository.findAllById(ids)
        }.filter { it.tenantId == command.actor.tenantId }.associateBy { it.id }
        details.filter { it.sourceVisitSessionDetailId != null }.forEach { detail ->
            val source = linkedVisitDetails[detail.sourceVisitSessionDetailId] ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            if (source.sourceOrderRequestId != null && (salesChannel != VISIT || command.visitSessionId == null || source.visitSessionId != command.visitSessionId || source.productVariantId != detail.productVariantId || (source.lineType != "restock" || detail.lineType != SALE) || source.saleQuantity != detail.quantity)) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        orderExecutionService.fulfillVisit(command.actor.tenantId, command.accountId, details.filter { it.lineType == SALE }.mapNotNull { detail ->
            linkedVisitDetails[detail.sourceVisitSessionDetailId]?.sourceOrderRequestId?.let { it to detail }
        })
        transaction.subtotalAmount = details.filter { it.lineType == SALE }.fold(BigDecimal.ZERO) { sum, d -> sum + d.amount }
        transaction.discountAmount = details.filter { it.lineType == RETURN }.fold(BigDecimal.ZERO) { sum, d -> sum - d.amount }
        transaction.totalAmount = transaction.subtotalAmount - transaction.discountAmount
        applyReceivable(command, transaction)
        if (salesChannel == VEHICLE_COURIER) {
            courierTradeStatementService.createVehicleCourierStatement(
                transaction,
                command.actor.userId,
                now,
            )
        }
        audit(
            command.actor,
            BusinessAuditAction.SALES_TRANSACTION_POSTED,
            transaction.id,
        )
        return salesEntityMapper.toDto(transaction).copy(
            details = details.map(salesEntityMapper::toDto),
        )
    }

    @Transactional
    fun reverse(command: ReverseSalesTransactionCommandDto): SalesTransactionDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, "sales.transaction", command.idempotencyKey)
        val original = salesTransactionHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.transactionId,
        ) ?: throw BusinessException(ErrorCode.SALES_TRANSACTION_NOT_FOUND)
        val account = accountRepository.findByTenantIdAndId(
            command.actor.tenantId,
            original.accountId,
        ) ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        authorizationService.requireOwnerOrAdmin(command.actor, account.ownerUserId)
        if (original.salesChannel == MANUAL) authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        if (command.reason.isBlank() || command.idempotencyKey.isBlank()) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        salesTransactionHeaderRepository.findByTenantIdAndIdempotencyKey(command.actor.tenantId, command.idempotencyKey)?.let {
            if (it.originalTransactionId != original.id || it.note != command.reason.trim()) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            return toDetailedDto(it)
        }
        if (original.status != POSTED || original.originalTransactionId != null) {
            throw BusinessException(ErrorCode.OPERATION_ALREADY_REVERSED)
        }
        val originalDetails = salesTransactionDetailRepository
            .findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(
                command.actor.tenantId,
                original.id,
            )
        if (linkedSalesReturnService.returned(command.actor.tenantId,
                originalDetails.filter { it.lineType == SALE }.map { it.id }).values.any { it > 0 }) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val returnDetailIds = originalDetails
            .filter { it.lineType == RETURN }
            .map { it.id }
        val returnInspectionsByDetailId = if (returnDetailIds.isNotEmpty()) {
            returnDetailIds
                .chunked(MAX_LINES)
                .flatMap { detailIds ->
                    returnInspectionRepository.findAllByTenantIdAndSalesTransactionDetailIdIn(
                        command.actor.tenantId,
                        detailIds,
                    )
                }
                .associateBy { it.salesTransactionDetailId }
                .also { inspections ->
                    if (inspections.size != returnDetailIds.size) {
                        throw BusinessException(ErrorCode.RETURN_INSPECTION_NOT_FOUND)
                    }
                    if (inspections.values.any { it.status != INSPECTION_PENDING }) {
                        throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                    }
                }
        } else {
            emptyMap()
        }
        val now = clock.instant()
        original.status = REVERSED
        original.updatedAt = now
        val reversal = SalesTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            accountId = original.accountId,
            salesRepUserId = original.salesRepUserId,
            visitSessionId = original.visitSessionId,
            courierShipmentId = null,
            originalTransactionId = original.id,
            transactionType = original.transactionType,
            status = POSTED,
            transactionAt = now.atZone(ZoneId.of(tenantService.getActiveTenant(command.actor.tenantId).timezone))
                .toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
            subtotalAmount = original.subtotalAmount,
            discountAmount = original.discountAmount,
            totalAmount = original.totalAmount,
            signatureStorageKey = null,
            signatureSha256 = null,
            postedAt = now,
            idempotencyKey = command.idempotencyKey,
            note = command.reason.trim(),
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            salesChannel = original.salesChannel,
            inventorySourceStockLocationId = original.inventorySourceStockLocationId,
            deliveryMemo = original.deliveryMemo,
            createdByUserId = command.actor.userId,
            postedByUserId = command.actor.userId,
            manualEntryReason = command.reason.trim().takeIf { original.salesChannel == MANUAL },
        )
        jpaInsertRepository.insert(reversal)
        val vehicleLocation = inventoryService.getVehicleLocation(
            ActorDto(
                tenantId = original.tenantId,
                userId = original.salesRepUserId,
                role = AuthorizationService.SALES_REP_ROLE,
            ),
        )
        val reversalDetails = originalDetails.map { originalDetail ->
            val detail = SalesTransactionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = originalDetail.tenantId,
                salesTransactionId = reversal.id,
                productVariantId = originalDetail.productVariantId,
                lineType = originalDetail.lineType,
                quantity = originalDetail.quantity,
                unitPriceSnapshot = originalDetail.unitPriceSnapshot,
                amount = originalDetail.amount,
                unitCostSnapshot = originalDetail.unitCostSnapshot,
                dispatchUnitPriceSnapshot = originalDetail.dispatchUnitPriceSnapshot,
                costAmount = originalDetail.costAmount,
                createdAt = now,
                purchaseUnitPriceSnapshot = originalDetail.purchaseUnitPriceSnapshot,
                defaultSalePriceSnapshot = originalDetail.defaultSalePriceSnapshot,
                recommendedRetailPriceSnapshot = originalDetail.recommendedRetailPriceSnapshot,
                recommendedSaleUnitPriceSnapshot = originalDetail.recommendedSaleUnitPriceSnapshot,
                priceSourceType = originalDetail.priceSourceType, priceSourceId = originalDetail.priceSourceId,
                priceReferenceDate = originalDetail.priceReferenceDate,
                priceOverrideReason = originalDetail.priceOverrideReason,
                priceOverriddenByUserId = originalDetail.priceOverriddenByUserId,
                priceOverriddenAt = originalDetail.priceOverriddenAt,
                internalSupplyCostUnitSnapshot = originalDetail.internalSupplyCostUnitSnapshot,
                internalSupplyAmount = originalDetail.internalSupplyAmount,
                companyMarginAmount = originalDetail.companyMarginAmount,
                repMarginAmount = originalDetail.repMarginAmount,
                totalMarginAmount = originalDetail.totalMarginAmount,
                originalSalesTransactionDetailId = originalDetail.originalSalesTransactionDetailId,
                returnReasonCode = originalDetail.returnReasonCode,
                unlinkedReturnReason = originalDetail.unlinkedReturnReason, memo = originalDetail.memo,
            )
            jpaInsertRepository.insert(detail)
            val locationId = if (originalDetail.lineType == RETURN) {
                returnInspectionsByDetailId.getValue(originalDetail.id).stockLocationId
            } else {
                vehicleLocation.id
            }
            val signedQuantity = when (originalDetail.lineType) {
                SALE, SAMPLE -> originalDetail.quantity
                RETURN -> -originalDetail.quantity
                else -> throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            }
            detail.inventoryOutMovementId = applyInventory(
                reversal,
                detail,
                locationId,
                InventoryService.REVERSAL,
                signedQuantity,
                "${command.idempotencyKey}:inventory:${detail.id}",
            )
            detail
        }
        if (returnInspectionsByDetailId.isNotEmpty()) {
            returnInspectionRepository.deleteAll(returnInspectionsByDetailId.values)
        }
        if (original.totalAmount != BigDecimal.ZERO) {
            val signedAmount = original.totalAmount.negate()
            if (signedAmount != BigDecimal.ZERO) {
                receivableService.applyEntry(
                    ReceivableEntryCommandDto(
                        tenantId = original.tenantId,
                        accountId = original.accountId,
                        salesTransactionId = reversal.id,
                        paymentId = null,
                        entryType = ReceivableService.REVERSAL,
                        signedAmount = signedAmount,
                        occurredAt = now,
                        idempotencyKey = "${command.idempotencyKey}:receivable",
                        note = command.reason,
                        createdByUserId = command.actor.userId,
                    ),
                )
            }
        }
        audit(
            command.actor,
            BusinessAuditAction.SALES_TRANSACTION_REVERSED,
            reversal.id,
        )
        orderExecutionService.reverseSales(command.actor.tenantId, originalDetails.map { it.id })
        return salesEntityMapper.toDto(reversal).copy(
            details = reversalDetails.map(salesEntityMapper::toDto),
        )
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<SalesTransactionDto> {
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        val page = salesTransactionHeaderRepository.findAllByTenantIdAndAccountIdAndStatusNot(
            actor.tenantId,
            accountId,
            "draft",
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "transactionAt", "id"),
            ),
        )
        val detailsByTransactionId = if (page.isEmpty) {
            emptyMap()
        } else {
            salesTransactionDetailRepository
                .findAllByTenantIdAndSalesTransactionIdInOrderBySalesTransactionIdAscCreatedAtAsc(
                    actor.tenantId,
                    page.content.map(SalesTransactionHeaderEntity::id),
                )
                .groupBy(SalesTransactionDetailEntity::salesTransactionId)
        }
        val originalsForPage = page.content.filter { it.status == POSTED && it.originalTransactionId == null }
            .flatMap { detailsByTransactionId[it.id].orEmpty().filter { d -> d.lineType == SALE } }
        val returned = linkedSalesReturnService.returned(actor.tenantId, originalsForPage.map { it.id })
        return PageResultDto(
            items = page.content.map { transaction ->
                salesEntityMapper.toDto(transaction).copy(
                    details = detailsByTransactionId[transaction.id]
                        .orEmpty()
                        .map { detail -> salesEntityMapper.toDto(detail).copy(
                            remainingReturnQuantity = if (transaction.status == POSTED && transaction.originalTransactionId == null && detail.lineType == SALE)
                                (detail.quantity.toLong() - (returned[detail.id] ?: 0L)).coerceAtLeast(0).toInt() else null,
                        ) },
                )
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    private fun applyReceivable(
        command: CreateSalesTransactionCommandDto,
        transaction: SalesTransactionHeaderEntity,
    ) {
        listOf(ReceivableService.SALE to transaction.subtotalAmount,
            ReceivableService.RETURN_CREDIT to transaction.discountAmount.negate()).forEachIndexed { index, (type, amount) ->
            if (amount.signum() != 0) receivableService.applyEntry(
                ReceivableEntryCommandDto(
                    tenantId = command.actor.tenantId, accountId = command.accountId,
                    salesTransactionId = transaction.id, paymentId = null, entryType = type,
                    signedAmount = amount, occurredAt = command.transactionAt,
                    idempotencyKey = "${command.idempotencyKey}:receivable:$type", note = command.note,
                    createdByUserId = command.actor.userId, groupSequenceNo = index + 1,
                ),
            )
        }
    }

    private fun applyInventory(
        transaction: SalesTransactionHeaderEntity,
        detail: SalesTransactionDetailEntity,
        locationId: UUID,
        movementType: String,
        signedQuantity: Int,
        idempotencyKey: String,
    ): UUID {
        return inventoryService.applyMovement(
            InventoryMovementCommandDto(
                tenantId = transaction.tenantId,
                stockLocationId = locationId,
                productVariantId = detail.productVariantId,
                movementType = movementType,
                signedQuantity = signedQuantity,
                unitCostSnapshot = detail.unitCostSnapshot,
                sourceType = "sales_transaction",
                sourceId = transaction.id,
                sourceLineId = detail.id,
                occurredAt = transaction.transactionAt,
                effectiveBusinessDate = transaction.transactionAt.atZone(java.time.ZoneOffset.UTC).toLocalDate(),
                idempotencyKey = idempotencyKey,
                createdByUserId = transaction.postedByUserId ?: transaction.createdByUserId,
                internalSupplyUnitCostSnapshot = detail.internalSupplyCostUnitSnapshot,
            ),
        ).id
    }

    private fun toDetailedDto(
        transaction: SalesTransactionHeaderEntity,
    ): SalesTransactionDto = salesEntityMapper.toDto(transaction).copy(
        details = salesTransactionDetailRepository
            .findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(
                transaction.tenantId,
                transaction.id,
            )
            .map(salesEntityMapper::toDto),
    )

    private fun validate(command: CreateSalesTransactionCommandDto) {
        val duplicateVariants = command.lines
            .groupingBy { Triple(it.productVariantId, canonicalLineAction(command, it), it.originalSalesTransactionDetailId) }
            .eachCount()
            .any { it.value > 1 }
        if (
            command.transactionType !in DIRECT_TRANSACTION_TYPES ||
            command.lines.isEmpty() ||
            command.lines.size > MAX_LINES ||
            duplicateVariants ||
            command.lines.any {
                it.quantity <= 0 || it.unitPrice < BigDecimal.ZERO || it.unitPrice.scale() > 4 ||
                    it.unitPrice.precision() - it.unitPrice.scale() > 14
            } ||
            command.discountAmount.compareTo(BigDecimal.ZERO) != 0 ||
            command.lines.any { line ->
                val action = canonicalLineAction(command, line)
                action !in LINE_ACTIONS ||
                    (action != RETURN && line.originalSalesTransactionDetailId != null) ||
                    (action == SALE && line.unitPrice.signum() <= 0) ||
                    (action == SAMPLE && line.unitPrice.compareTo(BigDecimal.ZERO) != 0) ||
                    (action == RETURN && line.returnReasonCode == null) ||
                    (action == RETURN && line.originalSalesTransactionDetailId == null &&
                        line.unlinkedReturnReason.isNullOrBlank())
            } ||
            (command.lines.any { canonicalLineAction(command, it) == SAMPLE } &&
                command.lines.any { canonicalLineAction(command, it) != SAMPLE }) ||
            command.salesChannel?.let { it !in DIRECT_SALES_CHANNELS } == true ||
            (command.salesChannel == VEHICLE_COURIER && command.visitSessionId != null) ||
            command.lines.any { (it.priceChangeReason?.length ?: 0) > MAX_PRICE_REASON_LENGTH }
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun canonicalLineAction(
        command: CreateSalesTransactionCommandDto,
        line: SalesLineCommandDto,
    ): String = line.lineAction ?: when (command.transactionType) {
        VISIT_SALE -> SALE
        RETURN -> RETURN
        SAMPLE -> SAMPLE
        else -> throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
    }

    private fun canonicalTransactionType(lineActions: List<String>): String = when {
        lineActions.all { it == SAMPLE } -> SAMPLE
        lineActions.all { it == RETURN } -> RETURN
        lineActions.all { it == SALE } -> SALE
        SALE in lineActions && RETURN in lineActions -> SALE_RETURN
        else -> throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
    }

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "sales_transaction_header",
                entityId = entityId,
            ),
        )
    }

    companion object {
        const val VISIT_SALE = "visit_sale"
        const val COURIER_SALE = "courier_sale"
        const val VISIT = "visit"
        const val MANUAL = "manual"
        const val VEHICLE_COURIER = "vehicle_courier"
        const val MAX_PRICE_REASON_LENGTH = 500
        const val SALE = "sale"
        const val SALE_RETURN = "sale_return"
        const val RETURN = "return"
        const val SAMPLE = "sample"
        const val POSTED = "posted"
        const val REVERSED = "reversed"
        const val INSPECTION_PENDING = "pending_inspection"
        const val MAX_LINES = 100
        const val DISPATCH_PRICE_TYPE = "dispatch"
        val DIRECT_TRANSACTION_TYPES = setOf(VISIT_SALE, RETURN, SAMPLE)
        val DIRECT_SALES_CHANNELS = setOf(MANUAL, VEHICLE_COURIER)
        val LINE_ACTIONS = setOf(SALE, RETURN, SAMPLE)
    }
}
