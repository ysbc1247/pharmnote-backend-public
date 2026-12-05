package com.pharmacy.backend.supply.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.supply.dto.CreateInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyDto
import com.pharmacy.backend.supply.dto.InternalSupplyLineCommandDto
import com.pharmacy.backend.supply.dto.PostInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReceiveInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReverseInternalSupplyCommandDto
import com.pharmacy.backend.supply.entity.InternalSupplyDetailEntity
import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import com.pharmacy.backend.supply.mapper.InternalSupplyEntityMapper
import com.pharmacy.backend.supply.repository.InternalSupplyDetailRepository
import com.pharmacy.backend.supply.repository.InternalSupplyHeaderRepository
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class InternalSupplyService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val internalSupplyHeaderRepository: InternalSupplyHeaderRepository,
    private val internalSupplyDetailRepository: InternalSupplyDetailRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val inventoryService: InventoryService,
    private val internalSupplyEntityMapper: InternalSupplyEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
) {

    @Transactional
    fun create(command: CreateInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        validateLines(command.lines)
        internalSupplyHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (
                existing.fromStockLocationId != command.fromStockLocationId ||
                existing.toStockLocationId != command.toStockLocationId
            ) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toDetailedDto(existing)
        }
        validateLocations(
            command.actor.tenantId,
            command.fromStockLocationId,
            command.toStockLocationId,
        )
        val destinationOwnerId = stockLocationRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.toStockLocationId,
        )?.ownerUserId ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val variantIds = command.lines.map { it.productVariantId }
        val variantsById = productVariantRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            variantIds,
        ).associateBy { it.id }
        if (variantsById.keys != variantIds.toSet()) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val dispatchPricesByProductId = dispatchPrices(
            command.actor.tenantId,
            variantsById.values.map { it.productId }.toSet(),
            command.supplyDate,
        )
        val now = clock.instant()
        val header = InternalSupplyHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            fromStockLocationId = command.fromStockLocationId,
            toStockLocationId = command.toStockLocationId,
            originalTransactionId = null,
            status = POSTED,
            supplyDate = command.supplyDate,
            totalValue = BigDecimal.ZERO,
            postedAt = now,
            postedByUserId = command.actor.userId,
            receivedAt = now,
            receivedByUserId = destinationOwnerId,
            receiptIdempotencyKey = null,
            idempotencyKey = command.idempotencyKey,
            note = normalize(command.note),
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            salesRepUserId = destinationOwnerId,
        )
        jpaInsertRepository.insert(header)
        val details = command.lines.map { line ->
            val balance = inventoryService.getBalanceForUpdate(
                command.actor.tenantId,
                command.fromStockLocationId,
                line.productVariantId,
            )
            if (balance.quantity < line.quantity) {
                throw BusinessException(ErrorCode.INSUFFICIENT_STOCK)
            }
            val productPrice = dispatchPricesByProductId.getValue(
                variantsById.getValue(line.productVariantId).productId,
            )
            val dispatchUnitPrice = productPrice.dispatchUnitPrice
            val amount = dispatchUnitPrice
                .multiply(line.quantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            val detail = InternalSupplyDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                internalSupplyId = header.id,
                productVariantId = line.productVariantId,
                quantity = line.quantity,
                unitCostSnapshot = balance.averageUnitCost,
                dispatchUnitPriceSnapshot = dispatchUnitPrice,
                amount = amount,
                createdAt = now,
                productPriceId = productPrice.id,
            )
            applyPair(
                header = header,
                detail = detail,
                occurredAt = now,
                keyPrefix = command.idempotencyKey,
            )
            jpaInsertRepository.insert(detail)
            detail
        }
        header.totalValue = details.fold(BigDecimal.ZERO) { total, detail ->
            total.add(detail.amount)
        }
        audit(command.actor, BusinessAuditAction.INTERNAL_SUPPLY_DISPATCHED, header.id)
        return internalSupplyEntityMapper.toDto(header).copy(
            details = details.map(internalSupplyEntityMapper::toDto),
        )
    }

    @Transactional
    fun post(command: PostInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        val header = internalSupplyHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.supplyId,
        ) ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NOT_FOUND)
        if (header.status == POSTED) {
            return toDetailedDto(header)
        }
        if (header.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        validateLocations(
            command.actor.tenantId,
            header.fromStockLocationId,
            requireNotNull(header.toStockLocationId),
        )
        val details = internalSupplyDetailRepository
            .findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
                command.actor.tenantId,
                header.id,
            )
        val now = clock.instant()
        val variantsById = productVariantRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            details.map { it.productVariantId },
        ).associateBy { it.id }
        val dispatchPricesByProductId = dispatchPrices(
            command.actor.tenantId,
            variantsById.values.map { it.productId }.toSet(),
            header.supplyDate,
        )
        details.forEach { detail ->
            val sourceBalance = inventoryService.getBalanceForUpdate(
                command.actor.tenantId,
                header.fromStockLocationId,
                detail.productVariantId,
            )
            if (sourceBalance.quantity < detail.quantity) {
                throw BusinessException(ErrorCode.INSUFFICIENT_STOCK)
            }
            detail.unitCostSnapshot = sourceBalance.averageUnitCost
            detail.dispatchUnitPriceSnapshot = dispatchPricesByProductId.getValue(
                variantsById.getValue(detail.productVariantId).productId,
            ).dispatchUnitPrice
            detail.amount = detail.dispatchUnitPriceSnapshot
                .multiply(detail.quantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            detail.companyCostAmount = detail.unitCostSnapshot
                .multiply(detail.quantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            detail.companyMarginAmount = detail.amount.subtract(detail.companyCostAmount)
            applyPair(
                header = header,
                detail = detail,
                occurredAt = now,
                keyPrefix = "internal-supply:${header.id}:post",
            )
        }
        header.totalValue = details.fold(BigDecimal.ZERO) { total, detail ->
            total.add(detail.amount)
        }
        header.status = POSTED
        header.postedAt = now
        header.postedByUserId = command.actor.userId
        header.updatedAt = now
        audit(command.actor, BusinessAuditAction.INTERNAL_SUPPLY_DISPATCHED, header.id)
        return internalSupplyEntityMapper.toDto(header).copy(
            details = details.map(internalSupplyEntityMapper::toDto),
        )
    }

    @Transactional
    fun receive(command: ReceiveInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val header = internalSupplyHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.supplyId,
        ) ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NOT_FOUND)
        if (header.status == POSTED) {
            return toDetailedDto(header)
        }
        if (header.status != DISPATCHED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        validateLocations(
            command.actor.tenantId,
            header.fromStockLocationId,
            requireNotNull(header.toStockLocationId),
        )
        if (command.actor.role == AuthorizationService.SALES_REP_ROLE) {
            val vehicle = inventoryService.getVehicleLocation(command.actor)
            if (vehicle.id != header.toStockLocationId) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
        }
        val details = internalSupplyDetailRepository
            .findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
                command.actor.tenantId,
                header.id,
            )
        val now = clock.instant()
        details.forEach { detail ->
            applyInbound(
                header = header,
                detail = detail,
                occurredAt = now,
                idempotencyKey = "${command.idempotencyKey}:receive:${detail.id}",
            )
        }
        header.status = POSTED
        header.receivedAt = now
        header.receivedByUserId = command.actor.userId
        header.receiptIdempotencyKey = command.idempotencyKey
        header.updatedAt = now
        audit(command.actor, BusinessAuditAction.INTERNAL_SUPPLY_RECEIVED, header.id)
        return internalSupplyEntityMapper.toDto(header).copy(
            details = details.map(internalSupplyEntityMapper::toDto),
        )
    }

    @Transactional
    fun reverse(command: ReverseInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        internalSupplyHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { return toDetailedDto(it) }
        val original = internalSupplyHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.supplyId,
        ) ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NOT_FOUND)
        if (original.status != POSTED || original.originalTransactionId != null) {
            throw BusinessException(ErrorCode.OPERATION_ALREADY_REVERSED)
        }
        val originalDetails = internalSupplyDetailRepository
            .findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
                command.actor.tenantId,
                original.id,
            )
        val now = clock.instant()
        original.status = REVERSED
        original.updatedAt = now
        val reversal = InternalSupplyHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = original.tenantId,
            fromStockLocationId = requireNotNull(original.toStockLocationId),
            toStockLocationId = original.fromStockLocationId,
            originalTransactionId = original.id,
            status = POSTED,
            supplyDate = original.supplyDate,
            totalValue = original.totalValue,
            postedAt = now,
            postedByUserId = command.actor.userId,
            receivedAt = now,
            receivedByUserId = command.actor.userId,
            receiptIdempotencyKey = null,
            idempotencyKey = command.idempotencyKey,
            note = command.reason.trim(),
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(reversal)
        val reversalDetails = originalDetails.map { originalDetail ->
            val detail = InternalSupplyDetailEntity(
                id = UUID.randomUUID(),
                tenantId = originalDetail.tenantId,
                internalSupplyId = reversal.id,
                productVariantId = originalDetail.productVariantId,
                quantity = originalDetail.quantity,
                unitCostSnapshot = originalDetail.unitCostSnapshot,
                dispatchUnitPriceSnapshot = originalDetail.dispatchUnitPriceSnapshot,
                amount = originalDetail.amount,
                createdAt = now,
                productPriceId = originalDetail.productPriceId,
            )
            applyPair(
                header = reversal,
                detail = detail,
                occurredAt = now,
                keyPrefix = command.idempotencyKey,
            )
            jpaInsertRepository.insert(detail)
            detail
        }
        audit(command.actor, BusinessAuditAction.INTERNAL_SUPPLY_REVERSED, reversal.id)
        return internalSupplyEntityMapper.toDto(reversal).copy(
            details = reversalDetails.map(internalSupplyEntityMapper::toDto),
        )
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<InternalSupplyDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.DESC, "supplyDate", "id"),
        )
        val page: Page<InternalSupplyHeaderEntity> =
            if (actor.role == AuthorizationService.ADMIN_ROLE) {
                internalSupplyHeaderRepository.findAllByTenantId(actor.tenantId, pageable)
            } else {
                val vehicle = inventoryService.getVehicleLocation(actor)
                internalSupplyHeaderRepository.findAllByLocation(
                    actor.tenantId,
                    vehicle.id,
                    pageable,
                )
            }
        val pageDetails = if (page.isEmpty) {
            emptyList()
        } else {
            internalSupplyDetailRepository
                .findAllByTenantIdAndInternalSupplyIdInOrderByInternalSupplyIdAscCreatedAtAsc(
                    actor.tenantId,
                    page.content.map(InternalSupplyHeaderEntity::id),
                )
        }
        val variants = if (pageDetails.isEmpty()) emptyMap() else {
            productVariantRepository.findAllByTenantIdAndIdIn(
                actor.tenantId,
                pageDetails.map { it.productVariantId },
            ).associateBy { it.id }
        }
        val products = if (variants.isEmpty()) emptyMap() else {
            productRepository.findAllByTenantIdAndIdIn(
                actor.tenantId,
                variants.values.map { it.productId }.toSet(),
            ).associateBy { it.id }
        }
        val detailsBySupplyId = pageDetails.groupBy(InternalSupplyDetailEntity::internalSupplyId)
        return PageResultDto(
            items = page.content.map { header ->
                internalSupplyEntityMapper.toDto(header).copy(
                    details = detailsBySupplyId[header.id]
                        .orEmpty()
                        .map { detail ->
                            val variant = variants[detail.productVariantId]
                            val product = variant?.let { products[it.productId] }
                            internalSupplyEntityMapper.toDto(detail).copy(
                                productId = variant?.productId,
                                productCode = product?.code,
                                productName = product?.name,
                                productNameAbbr = product?.productNameAbbr,
                                variantName = variant?.displayName,
                                specification = variant?.specificationText,
                                unitCode = product?.baseUnitCode,
                            )
                        },
                )
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    private fun applyPair(
        header: InternalSupplyHeaderEntity,
        detail: InternalSupplyDetailEntity,
        occurredAt: java.time.Instant,
        keyPrefix: String,
    ) {
        applyOutbound(
            header = header,
            detail = detail,
            occurredAt = occurredAt,
            idempotencyKey = "$keyPrefix:out:${detail.id}",
        )
        applyInbound(
            header = header,
            detail = detail,
            occurredAt = occurredAt,
            idempotencyKey = "$keyPrefix:in:${detail.id}",
        )
    }

    private fun applyOutbound(
        header: InternalSupplyHeaderEntity,
        detail: InternalSupplyDetailEntity,
        occurredAt: java.time.Instant,
        idempotencyKey: String,
    ) {
        detail.sourceInventoryMovementId = inventoryService.applyMovement(
            InventoryMovementCommandDto(
                tenantId = header.tenantId,
                stockLocationId = header.fromStockLocationId,
                productVariantId = detail.productVariantId,
                movementType = InventoryService.SUPPLY_OUT,
                signedQuantity = -detail.quantity,
                unitCostSnapshot = detail.unitCostSnapshot,
                sourceType = "internal_supply",
                sourceId = header.id,
                sourceLineId = detail.id,
                occurredAt = occurredAt,
                idempotencyKey = idempotencyKey,
                createdByUserId = requireNotNull(header.postedByUserId),
            ),
        ).id
    }

    private fun applyInbound(
        header: InternalSupplyHeaderEntity,
        detail: InternalSupplyDetailEntity,
        occurredAt: java.time.Instant,
        idempotencyKey: String,
    ) {
        detail.destinationInventoryMovementId = inventoryService.applyMovement(
            InventoryMovementCommandDto(
                tenantId = header.tenantId,
                stockLocationId = requireNotNull(header.toStockLocationId),
                productVariantId = detail.productVariantId,
                movementType = InventoryService.SUPPLY_IN,
                signedQuantity = detail.quantity,
                unitCostSnapshot = detail.unitCostSnapshot,
                sourceType = "internal_supply",
                sourceId = header.id,
                sourceLineId = detail.id,
                occurredAt = occurredAt,
                idempotencyKey = idempotencyKey,
                createdByUserId = requireNotNull(header.postedByUserId),
            ),
        ).id
    }

    private fun validateLocations(tenantId: UUID, fromId: UUID, toId: UUID) {
        if (fromId == toId) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val from = stockLocationRepository.findByTenantIdAndId(tenantId, fromId)
            ?.takeIf {
                it.locationType == InventoryService.CENTRAL_LOCATION &&
                    it.status == InventoryService.ACTIVE_STATUS
            }
            ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val to = stockLocationRepository.findByTenantIdAndId(tenantId, toId)
            ?.takeIf {
                it.locationType == InventoryService.VEHICLE_LOCATION &&
                    it.status == InventoryService.ACTIVE_STATUS
            }
            ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        if (from.id == to.id) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun dispatchPrices(
        tenantId: UUID,
        productIds: Set<UUID>,
        effectiveOn: LocalDate,
    ) = productPriceRepository.findAllEffectivePrices(
        tenantId,
        productIds,
        effectiveOn,
        DISPATCH_PRICE_TYPE,
    ).associateBy { it.productId }.also {
        if (it.keys != productIds) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun validateLines(lines: List<InternalSupplyLineCommandDto>) {
        val duplicateVariants = lines
            .groupingBy(InternalSupplyLineCommandDto::productVariantId)
            .eachCount()
            .any { it.value > 1 }
        if (
            lines.isEmpty() ||
            lines.size > MAX_LINES ||
            duplicateVariants ||
            lines.any { it.quantity <= 0 }
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun toDetailedDto(header: InternalSupplyHeaderEntity): InternalSupplyDto =
        internalSupplyEntityMapper.toDto(header).copy(
            details = internalSupplyDetailRepository
                .findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
                    header.tenantId,
                    header.id,
                )
                .map(internalSupplyEntityMapper::toDto),
        )

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "internal_supply_header",
                entityId = entityId,
            ),
        )
    }

    private companion object {
        const val DRAFT = "draft"
        const val POSTED = "posted"
        const val DISPATCHED = "dispatched"
        const val REVERSED = "reversed"
        const val MAX_LINES = 100
        const val DISPATCH_PRICE_TYPE = "dispatch"
    }
}
