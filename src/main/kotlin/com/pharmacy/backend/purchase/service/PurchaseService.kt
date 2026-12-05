package com.pharmacy.backend.purchase.service

import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.common.math.inventoryQuantity
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.entity.PackUnitEntity
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.purchase.dto.CreatePurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PostPurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PurchaseLineCommandDto
import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import com.pharmacy.backend.purchase.dto.ReversePurchaseCommandDto
import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import com.pharmacy.backend.purchase.mapper.PurchaseEntityMapper
import com.pharmacy.backend.purchase.repository.PurchaseTransactionDetailRepository
import com.pharmacy.backend.purchase.repository.PurchaseTransactionHeaderRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PurchaseService(
    private val auditEventRepository: AuditEventRepository,
    private val jpaInsertRepository: JpaInsertRepository,
    private val purchaseTransactionHeaderRepository: PurchaseTransactionHeaderRepository,
    private val purchaseTransactionDetailRepository: PurchaseTransactionDetailRepository,
    private val supplierRepository: SupplierRepository,
    private val supplierProductMappingRepository: SupplierProductMappingRepository,
    private val supplierProductPriceRepository: SupplierProductPriceRepository,
    private val appUserRepository: AppUserRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val packUnitRepository: PackUnitRepository,
    private val inventoryService: InventoryService,
    private val purchaseEntityMapper: PurchaseEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
) {

    @Transactional
    fun create(command: CreatePurchaseCommandDto): PurchaseTransactionDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        validateLines(command.lines)
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, "warehouse.purchase", command.idempotencyKey)
        purchaseTransactionHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (!matches(existing, command)) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toDetailedDto(existing)
        }
        supplierRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.supplierId,
        ) ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        appUserRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.purchaserUserId,
        )?.takeIf {
            it.status == ACTIVE &&
                it.role in setOf(
                    AuthorizationService.ADMIN_ROLE,
                    AuthorizationService.SALES_REP_ROLE,
                )
        } ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val location = stockLocationRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.stockLocationId,
        )?.takeIf {
            it.locationType == InventoryService.CENTRAL_LOCATION &&
                it.status == InventoryService.ACTIVE_STATUS
        } ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val variantIds = command.lines.map { it.productVariantId }
        val variantsById = productVariantRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            variantIds,
        ).associateBy { it.id }
        if (variantsById.keys != variantIds.toSet()) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val supplierProductsById = supplierProductMappingRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            command.lines.map { it.supplierProductMappingId },
        ).associateBy { it.id }
        val pricesBySupplierProductId = supplierProductPriceRepository
            .findAllByTenantIdAndSupplierProductMappingIdInOrderBySupplierProductMappingIdAscEffectiveFromDesc(
                command.actor.tenantId,
                command.lines.map { it.supplierProductMappingId },
            ).groupBy { it.supplierProductMappingId }
        val packUnitsById = packUnitRepository
            .findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
                command.actor.tenantId,
                variantIds,
            ).filter { it.active && it.purchaseEnabled }.associateBy { it.id }
        val calculatedLines = command.lines.map { line ->
            val variant = variantsById.getValue(line.productVariantId)
            val supplierProduct = supplierProductsById[line.supplierProductMappingId]
                ?.takeIf {
                    it.supplierId == command.supplierId &&
                        it.productId == variant.productId &&
                        it.status == ACTIVE
                } ?: throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
            val effectivePrice = pricesBySupplierProductId[supplierProduct.id]
                .orEmpty()
                .firstOrNull { price ->
                    price.status == ACTIVE &&
                        !price.effectiveFrom.isAfter(command.transactionDate) &&
                        (price.effectiveTo == null ||
                            !command.transactionDate.isAfter(price.effectiveTo))
                } ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            calculateLine(line, packUnitsById, effectivePrice)
        }
        val totalAmount = calculatedLines.fold(BigDecimal.ZERO) { total, line ->
            total.add(line.purchaseAmount)
        }
        val now = clock.instant()
        val header = PurchaseTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            supplierId = command.supplierId,
            stockLocationId = location.id,
            courierShipmentId = null,
            originalTransactionId = null,
            purchaserUserId = command.purchaserUserId,
            status = DRAFT,
            purchaseType = WAREHOUSE,
            transactionDate = command.transactionDate,
            totalAmount = totalAmount,
            purchaseSupplyAmount = InclusiveWonTax.split(totalAmount).supply,
            purchaseVatAmount = InclusiveWonTax.split(totalAmount).vat,
            postedAt = null,
            postedByUserId = null,
            idempotencyKey = command.idempotencyKey,
            note = normalize(command.note),
            createdAt = now,
            updatedAt = now,
            entityVersion = 1,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
        )
        jpaInsertRepository.insert(header)
        val details = calculatedLines.map { calculated ->
            PurchaseTransactionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                purchaseTransactionId = header.id,
                productVariantId = calculated.productVariantId,
                supplierProductMappingId = calculated.supplierProductMappingId,
                packUnitId = calculated.packUnitId,
                packCount = calculated.packCount,
                conversionQuantitySnapshot = calculated.conversionQuantity,
                purchasedBaseQuantity = calculated.purchasedBaseQuantity,
                bonusBaseQuantity = calculated.bonusBaseQuantity,
                bonusPackUnitId = calculated.bonusPackUnitId,
                bonusPackCount = calculated.bonusPackCount,
                bonusConversionQuantitySnapshot = calculated.bonusConversionQuantity,
                totalReceivedBaseQuantity = calculated.totalReceivedBaseQuantity,
                purchaseBaseUnitPriceSnapshot = calculated.purchaseBaseUnitPrice,
                purchaseAmount = calculated.purchaseAmount,
                effectiveUnitCost = calculated.effectiveUnitCost,
                createdAt = now,
                chargeableUnitCodeSnapshot = calculated.chargeableUnitCode,
                bonusUnitCodeSnapshot = calculated.bonusUnitCode,
                supplierProductPriceId = calculated.supplierProductPriceId,
            ).also(jpaInsertRepository::insert)
        }
        audit(command.actor, BusinessAuditAction.PURCHASE_CREATED, header.id)
        return purchaseEntityMapper.toDto(header).copy(
            details = details.map(purchaseEntityMapper::toDto),
        )
    }

    @Transactional(readOnly = true)
    fun detail(actor: ActorDto, purchaseId: UUID): PurchaseTransactionDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val header = purchaseTransactionHeaderRepository.findByTenantIdAndId(actor.tenantId, purchaseId)
            ?: throw BusinessException(ErrorCode.PURCHASE_TRANSACTION_NOT_FOUND)
        val reversal = purchaseTransactionHeaderRepository.findByTenantIdAndOriginalTransactionId(actor.tenantId, purchaseId)
        return toDetailedDto(header).copy(
            reversalTransactionId = reversal?.id,
            reversalReason = reversal?.note,
            reversedAt = reversal?.postedAt,
            reversedByUserId = reversal?.postedByUserId,
        )
    }

    @Transactional
    fun post(command: PostPurchaseCommandDto): PurchaseTransactionDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        val header = purchaseTransactionHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.purchaseId,
        ) ?: throw BusinessException(ErrorCode.PURCHASE_TRANSACTION_NOT_FOUND)
        if (header.status == POSTED) {
            return toDetailedDto(header)
        }
        if (header.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val stockLocationId = header.stockLocationId
            ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val details = purchaseTransactionDetailRepository
            .findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
                command.actor.tenantId,
                header.id,
            )
        val now = clock.instant()
        details.forEach { detail ->
            detail.inventoryMovementId = inventoryService.applyMovement(
                InventoryMovementCommandDto(
                    tenantId = header.tenantId,
                    stockLocationId = stockLocationId,
                    productVariantId = detail.productVariantId,
                    movementType = InventoryService.PURCHASE_IN,
                    signedQuantity = detail.totalReceivedBaseQuantity,
                    unitCostSnapshot = requireNotNull(detail.effectiveUnitCost),
                    sourceType = "purchase_transaction_detail",
                    sourceId = detail.id,
                    sourceLineId = detail.id,
                    occurredAt = now,
                    idempotencyKey = "purchase:${header.id}:inventory:${detail.id}",
                    createdByUserId = command.actor.userId,
                ),
            ).id
        }
        header.status = POSTED
        header.postedAt = now
        header.postedByUserId = command.actor.userId
        header.updatedAt = now
        header.updatedByUserId = command.actor.userId
        audit(command.actor, BusinessAuditAction.PURCHASE_POSTED, header.id)
        return purchaseEntityMapper.toDto(header).copy(
            details = details.map(purchaseEntityMapper::toDto),
        )
    }

    @Transactional
    fun reverse(command: ReversePurchaseCommandDto): PurchaseTransactionDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        if (command.reason.isBlank() || command.idempotencyKey.isBlank()) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, "warehouse.purchase", command.idempotencyKey)
        purchaseTransactionHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let {
            if (it.originalTransactionId != command.purchaseId || it.note != command.reason.trim() || it.createdByUserId != command.actor.userId) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toDetailedDto(it)
        }
        val original = purchaseTransactionHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.purchaseId,
        ) ?: throw BusinessException(ErrorCode.PURCHASE_TRANSACTION_NOT_FOUND)
        if (
            original.status != POSTED ||
            original.originalTransactionId != null ||
            original.stockLocationId == null
        ) {
            throw BusinessException(ErrorCode.OPERATION_ALREADY_REVERSED)
        }
        val originalDetails = purchaseTransactionDetailRepository
            .findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
                command.actor.tenantId,
                original.id,
            )
        val now = clock.instant()
        original.status = REVERSED
        original.updatedAt = now
        original.updatedByUserId = command.actor.userId
        val reversal = PurchaseTransactionHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = original.tenantId,
            supplierId = original.supplierId,
            stockLocationId = original.stockLocationId,
            courierShipmentId = null,
            originalTransactionId = original.id,
            purchaserUserId = original.purchaserUserId,
            status = POSTED,
            purchaseType = WAREHOUSE,
            transactionDate = original.transactionDate,
            totalAmount = original.totalAmount,
            purchaseSupplyAmount = original.purchaseSupplyAmount,
            purchaseVatAmount = original.purchaseVatAmount,
            postedAt = now,
            postedByUserId = command.actor.userId,
            idempotencyKey = command.idempotencyKey,
            note = command.reason.trim(),
            createdAt = now,
            updatedAt = now,
            entityVersion = 1,
        )
        jpaInsertRepository.insert(reversal)
        val reversalDetails = originalDetails.map { originalDetail ->
            val detail = PurchaseTransactionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = originalDetail.tenantId,
                purchaseTransactionId = reversal.id,
                productVariantId = originalDetail.productVariantId,
                supplierProductMappingId = originalDetail.supplierProductMappingId,
                packUnitId = originalDetail.packUnitId,
                packCount = originalDetail.packCount,
                conversionQuantitySnapshot = originalDetail.conversionQuantitySnapshot,
                purchasedBaseQuantity = originalDetail.purchasedBaseQuantity,
                bonusBaseQuantity = originalDetail.bonusBaseQuantity,
                bonusPackUnitId = originalDetail.bonusPackUnitId,
                bonusPackCount = originalDetail.bonusPackCount,
                bonusConversionQuantitySnapshot = originalDetail.bonusConversionQuantitySnapshot,
                totalReceivedBaseQuantity = originalDetail.totalReceivedBaseQuantity,
                purchaseBaseUnitPriceSnapshot = originalDetail.purchaseBaseUnitPriceSnapshot,
                purchaseAmount = originalDetail.purchaseAmount,
                effectiveUnitCost = originalDetail.effectiveUnitCost,
                createdAt = now,
                chargeableUnitCodeSnapshot = originalDetail.chargeableUnitCodeSnapshot,
                bonusUnitCodeSnapshot = originalDetail.bonusUnitCodeSnapshot,
                supplierProductPriceId = originalDetail.supplierProductPriceId,
            )
            jpaInsertRepository.insert(detail)
            detail.inventoryMovementId = inventoryService.applyMovement(
                InventoryMovementCommandDto(
                    tenantId = reversal.tenantId,
                    stockLocationId = reversal.stockLocationId!!,
                    productVariantId = detail.productVariantId,
                    movementType = InventoryService.REVERSAL,
                    signedQuantity = -detail.totalReceivedBaseQuantity,
                    unitCostSnapshot = requireNotNull(detail.effectiveUnitCost),
                    sourceType = "purchase_transaction_detail",
                    sourceId = detail.id,
                    sourceLineId = detail.id,
                    occurredAt = now,
                    idempotencyKey = "${command.idempotencyKey}:inventory:${detail.id}",
                    createdByUserId = command.actor.userId,
                ),
            ).id
            detail
        }
        audit(command.actor, BusinessAuditAction.PURCHASE_REVERSED, reversal.id)
        return purchaseEntityMapper.toDto(reversal).copy(
            details = reversalDetails.map(purchaseEntityMapper::toDto),
        )
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<PurchaseTransactionDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val page = purchaseTransactionHeaderRepository.findAllByTenantId(
            actor.tenantId,
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "transactionDate", "id"),
            ),
        )
        val detailsByTransactionId = if (page.isEmpty) {
            emptyMap()
        } else {
            purchaseTransactionDetailRepository
                .findAllByTenantIdAndPurchaseTransactionIdInOrderByPurchaseTransactionIdAscCreatedAtAsc(
                    actor.tenantId,
                    page.content.map(PurchaseTransactionHeaderEntity::id),
                )
                .groupBy(PurchaseTransactionDetailEntity::purchaseTransactionId)
        }
        return PageResultDto(
            items = page.content.map { header ->
                purchaseEntityMapper.toDto(header).copy(
                    details = detailsByTransactionId[header.id]
                        .orEmpty()
                        .map(purchaseEntityMapper::toDto),
                )
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    private fun calculateLine(
        line: PurchaseLineCommandDto,
        packUnitsById: Map<UUID, PackUnitEntity>,
        supplierPrice: com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity,
    ): CalculatedPurchaseLine {
        val packUnit = line.packUnitId?.let {
            packUnitsById[it]
                ?.takeIf { pack -> pack.productVariantId == line.productVariantId }
                ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
        } ?: packUnitsById.values.firstOrNull {
            it.productVariantId == line.productVariantId && it.conversionQuantity == 1
        } ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
        val conversionQuantity = packUnit.conversionQuantity
        val purchasedBaseQuantity = if (line.packUnitId != null) {
            inventoryQuantity(line.packCount!!.toLong() * conversionQuantity)
        } else {
            line.purchasedBaseQuantity!!
        }
        val bonusPackUnit = line.bonusPackUnitId?.let {
            packUnitsById[it]
                ?.takeIf { pack -> pack.productVariantId == line.productVariantId }
                ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
        }
        val bonusConversionQuantity = bonusPackUnit?.conversionQuantity
        val bonusBaseQuantity = if (bonusPackUnit == null) {
            0
        } else {
            inventoryQuantity(line.bonusPackCount!!.toLong() * bonusConversionQuantity!!)
        }
        val purchaseBaseUnitPrice = supplierPrice.purchaseBaseUnitPrice
        val purchaseAmount = purchaseBaseUnitPrice.multiply(purchasedBaseQuantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP)
        val totalReceived = inventoryQuantity(purchasedBaseQuantity.toLong() + bonusBaseQuantity)
        val effectiveCost = purchaseAmount.divide(
            totalReceived.toBigDecimal(),
            InventoryService.COST_SCALE,
            RoundingMode.HALF_UP,
        )
        return CalculatedPurchaseLine(
            supplierProductMappingId = line.supplierProductMappingId,
            productVariantId = line.productVariantId,
            packUnitId = packUnit.id,
            packCount = line.packCount ?: purchasedBaseQuantity,
            chargeableUnitCode = packUnit.unitCode,
            conversionQuantity = conversionQuantity,
            purchasedBaseQuantity = purchasedBaseQuantity,
            bonusBaseQuantity = bonusBaseQuantity,
            bonusPackUnitId = bonusPackUnit?.id,
            bonusPackCount = line.bonusPackCount ?: 0,
            bonusUnitCode = bonusPackUnit?.unitCode ?: bonusPackUnit?.name,
            bonusConversionQuantity = bonusConversionQuantity,
            totalReceivedBaseQuantity = totalReceived,
            purchaseBaseUnitPrice = purchaseBaseUnitPrice,
            purchaseAmount = purchaseAmount,
            effectiveUnitCost = effectiveCost,
            supplierProductPriceId = supplierPrice.id,
        )
    }

    private fun validateLines(lines: List<PurchaseLineCommandDto>) {
        val duplicateVariants = lines.groupingBy(PurchaseLineCommandDto::productVariantId)
            .eachCount()
            .any { it.value > 1 }
        val invalidLine = lines.any { line ->
            val packMode = line.packUnitId != null &&
                line.packCount != null &&
                line.packCount > 0 &&
                line.purchasedBaseQuantity == null
            val baseMode = line.packUnitId == null &&
                line.packCount == null &&
                line.purchasedBaseQuantity != null &&
                line.purchasedBaseQuantity > 0
            val noBonus = line.bonusPackUnitId == null && line.bonusPackCount == null
            val packBonus = line.bonusPackUnitId != null &&
                line.bonusPackCount != null &&
                line.bonusPackCount > 0
            (!packMode && !baseMode) ||
                (!noBonus && !packBonus)
        }
        if (lines.isEmpty() || lines.size > MAX_LINES || duplicateVariants || invalidLine) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun toDetailedDto(
        header: PurchaseTransactionHeaderEntity,
    ): PurchaseTransactionDto = purchaseEntityMapper.toDto(header).copy(
        details = purchaseTransactionDetailRepository
            .findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
                header.tenantId,
                header.id,
            )
            .map(purchaseEntityMapper::toDto),
    )

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun matches(
        existing: PurchaseTransactionHeaderEntity,
        command: CreatePurchaseCommandDto,
    ): Boolean {
        if (
            existing.originalTransactionId != null ||
            existing.createdByUserId != command.actor.userId ||
            existing.supplierId != command.supplierId ||
            existing.stockLocationId != command.stockLocationId ||
            existing.purchaseType != WAREHOUSE ||
            existing.transactionDate != command.transactionDate ||
            existing.purchaserUserId != command.purchaserUserId ||
            existing.note != normalize(command.note)
        ) {
            return false
        }
        val details = purchaseTransactionDetailRepository
            .findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
                existing.tenantId,
                existing.id,
            )
        return details.size == command.lines.size &&
            details.sortedBy { it.productVariantId.toString() }.zip(command.lines.sortedBy { it.productVariantId.toString() }).all { (detail, line) ->
                detail.supplierProductMappingId == line.supplierProductMappingId &&
                    detail.productVariantId == line.productVariantId &&
                    (line.packUnitId == null || detail.packUnitId == line.packUnitId) &&
                    (line.packCount == null || detail.packCount == line.packCount) &&
                    detail.purchasedBaseQuantity == (
                        line.purchasedBaseQuantity
                            ?: detail.purchasedBaseQuantity
                        ) &&
                    detail.bonusPackUnitId == line.bonusPackUnitId &&
                    detail.bonusPackCount == (line.bonusPackCount ?: 0)
            }
    }

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "purchase_transaction_header",
                entityId = entityId,
            ),
        )
    }

    private data class CalculatedPurchaseLine(
        val supplierProductMappingId: UUID,
        val productVariantId: UUID,
        val packUnitId: UUID,
        val packCount: Int,
        val chargeableUnitCode: String,
        val conversionQuantity: Int,
        val purchasedBaseQuantity: Int,
        val bonusBaseQuantity: Int,
        val bonusPackUnitId: UUID?,
        val bonusPackCount: Int,
        val bonusUnitCode: String?,
        val bonusConversionQuantity: Int?,
        val totalReceivedBaseQuantity: Int,
        val purchaseBaseUnitPrice: BigDecimal,
        val purchaseAmount: BigDecimal,
        val effectiveUnitCost: BigDecimal,
        val supplierProductPriceId: UUID,
    )

    private companion object {
        const val DRAFT = "draft"
        const val POSTED = "posted"
        const val REVERSED = "reversed"
        const val WAREHOUSE = "warehouse_receipt"
        const val ACTIVE = "active"
        const val MAX_LINES = 100
    }
}
