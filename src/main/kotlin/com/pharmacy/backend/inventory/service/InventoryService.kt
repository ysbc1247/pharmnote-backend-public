package com.pharmacy.backend.inventory.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.common.text.productDisplayName
import com.pharmacy.backend.inventory.dto.InventoryAdjustmentCommandDto
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.dto.InventoryMovementDto
import com.pharmacy.backend.inventory.dto.StockBalanceDto
import com.pharmacy.backend.inventory.dto.StockLocationDto
import com.pharmacy.backend.inventory.entity.InventoryMovementEntity
import com.pharmacy.backend.inventory.entity.StockBalanceEntity
import com.pharmacy.backend.inventory.entity.StockLocationEntity
import com.pharmacy.backend.inventory.mapper.InventoryEntityMapper
import com.pharmacy.backend.inventory.repository.InventoryMovementRepository
import com.pharmacy.backend.inventory.repository.StockBalanceRepository
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class InventoryService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val stockBalanceRepository: StockBalanceRepository,
    private val inventoryMovementRepository: InventoryMovementRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val productFamilyRepository: com.pharmacy.backend.catalog.repository.ProductFamilyRepository,
    private val appUserRepository: com.pharmacy.backend.auth.repository.AppUserRepository,
    private val inventoryEntityMapper: InventoryEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
    private val tenantService: com.pharmacy.backend.tenant.service.TenantService,
) {

    @Transactional(readOnly = true)
    fun listLocations(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<StockLocationDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val page = stockLocationRepository.findAllByTenantIdAndStatus(
            tenantId = actor.tenantId,
            status = ACTIVE_STATUS,
            pageable = PageRequest.of(
                query.page,
                query.size,
                Sort.by(
                    Sort.Order.asc("locationType"),
                    Sort.Order.asc("name"),
                    Sort.Order.asc("id"),
                ),
            ),
        )
        return PageResultDto(
            items = page.content.map(inventoryEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun getCentralCourierSource(actor: ActorDto): StockLocationDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val location = stockLocationRepository.findByTenantIdAndLocationTypeAndStatus(
            actor.tenantId,
            CENTRAL_LOCATION,
            ACTIVE_STATUS,
        ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        return inventoryEntityMapper.toDto(location)
    }

    @Transactional(readOnly = true)
    fun listBalances(
        actor: ActorDto,
        locationId: UUID?,
        query: PageQueryDto,
    ): PageResultDto<StockBalanceDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val effectiveLocationId = when (actor.role) {
            AuthorizationService.ADMIN_ROLE -> locationId
            else -> {
                val ownLocation = getVehicleLocation(actor)
                if (locationId != null && locationId != ownLocation.id) {
                    throw BusinessException(ErrorCode.ACCESS_DENIED)
                }
                ownLocation.id
            }
        }
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.ASC, "productVariantId", "id"),
        )
        val balances = if (effectiveLocationId == null) {
            stockBalanceRepository.findAllByTenantId(actor.tenantId, pageable)
        } else {
            getLocation(actor.tenantId, effectiveLocationId)
            stockBalanceRepository.findAllByTenantIdAndStockLocationId(
                actor.tenantId,
                effectiveLocationId,
                pageable,
            )
        }
        return PageResultDto(
            items = withBalanceDisplayContext(
                actor.tenantId,
                balances.content.map(inventoryEntityMapper::toDto),
            ),
            page = balances.number,
            size = balances.size,
            totalElements = balances.totalElements,
            totalPages = balances.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun listMovements(
        actor: ActorDto,
        locationId: UUID?,
        query: PageQueryDto,
    ): PageResultDto<InventoryMovementDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val effectiveLocationId = when (actor.role) {
            AuthorizationService.ADMIN_ROLE -> locationId
            else -> {
                val ownLocation = getVehicleLocation(actor)
                if (locationId != null && locationId != ownLocation.id) {
                    throw BusinessException(ErrorCode.ACCESS_DENIED)
                }
                ownLocation.id
            }
        }
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.DESC, "occurredAt", "id"),
        )
        val movements = if (effectiveLocationId == null) {
            inventoryMovementRepository.findAllByTenantId(actor.tenantId, pageable)
        } else {
            getLocation(actor.tenantId, effectiveLocationId)
            inventoryMovementRepository.findAllByTenantIdAndStockLocationId(
                actor.tenantId,
                effectiveLocationId,
                pageable,
            )
        }
        return PageResultDto(
            items = withMovementDisplayContext(
                actor.tenantId,
                movements.content.map(inventoryEntityMapper::toDto),
            ),
            page = movements.number,
            size = movements.size,
            totalElements = movements.totalElements,
            totalPages = movements.totalPages,
        )
    }

    @Transactional
    fun adjust(command: InventoryAdjustmentCommandDto): InventoryMovementDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        if (command.signedQuantity == 0) {
            throw BusinessException(ErrorCode.INVALID_INVENTORY_MOVEMENT)
        }
        val movement = applyMovement(
            InventoryMovementCommandDto(
                tenantId = command.actor.tenantId,
                stockLocationId = command.stockLocationId,
                productVariantId = command.productVariantId,
                movementType = if (command.signedQuantity > 0) {
                    ADJUSTMENT_IN
                } else {
                    ADJUSTMENT_OUT
                },
                signedQuantity = command.signedQuantity,
                unitCostSnapshot = command.unitCost,
                sourceType = ADJUSTMENT_SOURCE,
                sourceId = command.actor.userId,
                sourceLineId = null,
                occurredAt = clock.instant(),
                idempotencyKey = command.idempotencyKey,
                createdByUserId = command.actor.userId,
                memo = command.reason,
            ),
        )
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.INVENTORY_ADJUSTED.code,
                entityType = "inventory_movement",
                entityId = movement.id,
                metadata = mapOf("reason" to command.reason),
            ),
        )
        return withMovementDisplayContext(command.actor.tenantId, listOf(movement)).single()
    }

    @Transactional
    fun applyMovement(command: InventoryMovementCommandDto): InventoryMovementDto {
        validateMovement(command)
        inventoryMovementRepository.findByTenantIdAndIdempotencyKey(
            command.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (!matches(existing, command)) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return inventoryEntityMapper.toDto(existing)
        }
        getLocation(command.tenantId, command.stockLocationId)
        productVariantRepository.findByTenantIdAndId(
            command.tenantId,
            command.productVariantId,
        ) ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        val existingBalance = stockBalanceRepository.findForUpdate(
            command.tenantId,
            command.stockLocationId,
            command.productVariantId,
        )
        val movementId = UUID.randomUUID()
        val balance = existingBalance ?: StockBalanceEntity(
            id = UUID.randomUUID(),
            tenantId = command.tenantId,
            stockLocationId = command.stockLocationId,
            productVariantId = command.productVariantId,
            quantity = 0,
            averageUnitCost = BigDecimal.ZERO.setScale(COST_SCALE),
            lastMovementAt = null,
            updatedAt = command.occurredAt,
            entityVersion = 0,
        )
        val newQuantity = balance.quantity + command.signedQuantity
        if (newQuantity < 0 && !command.allowNegativeStock) {
            throw BusinessException(ErrorCode.INSUFFICIENT_STOCK)
        }
        if (command.signedQuantity > 0) {
            balance.averageUnitCost = weightedAverage(
                currentQuantity = balance.quantity,
                currentCost = balance.averageUnitCost,
                addedQuantity = command.signedQuantity,
                addedCost = command.unitCostSnapshot,
            )
            balance.averageCompanyCost = weightedAverage(
                currentQuantity = balance.quantity,
                currentCost = balance.averageCompanyCost,
                addedQuantity = command.signedQuantity,
                addedCost = command.unitCostSnapshot,
            )
            balance.averageInternalSupplyCost = weightedAverage(
                currentQuantity = balance.quantity,
                currentCost = balance.averageInternalSupplyCost,
                addedQuantity = command.signedQuantity,
                addedCost = command.internalSupplyUnitCostSnapshot,
            )
        }
        balance.quantity = newQuantity
        balance.lastMovementAt = command.occurredAt
        balance.updatedAt = clock.instant()
        balance.lastInventoryMovementId = movementId
        val movement = InventoryMovementEntity(
            id = movementId,
            tenantId = command.tenantId,
            stockLocationId = command.stockLocationId,
            productVariantId = command.productVariantId,
            movementType = command.movementType,
            signedQuantity = command.signedQuantity,
            unitCostSnapshot = command.unitCostSnapshot.setScale(COST_SCALE),
            internalSupplyUnitCostSnapshot = command.internalSupplyUnitCostSnapshot.setScale(COST_SCALE),
            sourceType = command.sourceType,
            sourceId = command.sourceId,
            sourceLineId = command.sourceLineId,
            transferGroupId = command.transferGroupId,
            reversalOfInventoryMovementId = command.reversalOfInventoryMovementId,
            stockQuantityBefore = balance.quantity - command.signedQuantity,
            stockQuantityAfter = balance.quantity,
            effectiveBusinessDate = command.effectiveBusinessDate ?: command.occurredAt.atZone(
                java.time.ZoneId.of(tenantService.getActiveTenant(command.tenantId).timezone)).toLocalDate(),
            occurredAt = command.occurredAt,
            idempotencyKey = command.idempotencyKey,
            createdByUserId = command.createdByUserId,
            memo = command.memo,
            createdAt = clock.instant(),
        )
        jpaInsertRepository.insert(movement)
        if (existingBalance == null) {
            jpaInsertRepository.insert(balance)
        }
        return inventoryEntityMapper.toDto(movement)
    }

    @Transactional
    fun getBalanceForUpdate(
        tenantId: UUID,
        locationId: UUID,
        productVariantId: UUID,
    ): StockBalanceDto {
        val balance = stockBalanceRepository.findForUpdate(
            tenantId,
            locationId,
            productVariantId,
        ) ?: throw BusinessException(ErrorCode.STOCK_BALANCE_NOT_FOUND)
        return inventoryEntityMapper.toDto(balance)
    }

    @Transactional(readOnly = true)
    fun getVehicleLocation(actor: ActorDto): StockLocationDto {
        val location = stockLocationRepository
            .findByTenantIdAndOwnerUserIdAndLocationTypeAndStatus(
            actor.tenantId,
            actor.userId,
            VEHICLE_LOCATION,
            ACTIVE_STATUS,
        ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        return inventoryEntityMapper.toDto(location)
    }

    @Transactional(readOnly = true)
    fun getLocationDto(tenantId: UUID, locationId: UUID): UUID =
        getLocation(tenantId, locationId).id

    @Transactional(readOnly = true)
    fun getLocationByType(tenantId: UUID, locationType: String): StockLocationDto {
        val location = stockLocationRepository.findByTenantIdAndLocationTypeAndStatus(
            tenantId,
            locationType,
            ACTIVE_STATUS,
        ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        return inventoryEntityMapper.toDto(location)
    }

    @Transactional(readOnly = true)
    fun getAvailableQuantity(
        tenantId: UUID,
        locationId: UUID,
        productVariantId: UUID,
    ): Int = stockBalanceRepository
        .findByTenantIdAndStockLocationIdAndProductVariantId(
            tenantId,
            locationId,
            productVariantId,
        )
        ?.quantity ?: 0

    @Transactional
    fun getAvailableQuantityForUpdate(
        tenantId: UUID,
        locationId: UUID,
        productVariantId: UUID,
    ): Int = stockBalanceRepository.findForUpdate(
        tenantId,
        locationId,
        productVariantId,
    )?.quantity ?: 0

    private fun getLocation(tenantId: UUID, locationId: UUID): StockLocationEntity =
        stockLocationRepository.findByTenantIdAndId(tenantId, locationId)
            ?.takeIf { it.status == ACTIVE_STATUS }
            ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)

    private fun withBalanceDisplayContext(
        tenantId: UUID,
        balances: List<StockBalanceDto>,
    ): List<StockBalanceDto> {
        if (balances.isEmpty()) return balances
        val locations = stockLocationRepository.findAllByTenantIdAndIdIn(
            tenantId,
            balances.map(StockBalanceDto::stockLocationId).toSet(),
        ).associateBy(StockLocationEntity::id)
        val variants = productVariantRepository.findAllByTenantIdAndIdIn(
            tenantId,
            balances.map(StockBalanceDto::productVariantId).toSet(),
        ).associateBy { it.id }
        val products = variants.values.map { it.productId }.distinct().chunked(100).flatMap {
            productRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val families = products.values.mapNotNull { it.productFamilyId }.distinct().chunked(100).flatMap {
            productFamilyRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val owners = locations.values.mapNotNull { it.ownerUserId }.distinct().chunked(100).flatMap {
            appUserRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        return balances.map { balance ->
            val location = locations[balance.stockLocationId]
            val variant = variants[balance.productVariantId]
            val product = variant?.productId?.let(products::get)
            val family = product?.productFamilyId?.let(families::get)
            balance.copy(
                productId = product?.id,
                productName = product?.name,
                variantName = variant?.displayName,
                productSpecification = variant?.specificationText,
                baseUnitCode = product?.baseUnitCode,
                productCategory = product?.category,
                productFamilyId = family?.id,
                productFamilyName = family?.name,
                stockLocationOwnerName = location?.ownerUserId?.let(owners::get)?.displayName,
                stockLocationStatus = location?.status,
                stockLocationName = location?.name,
                stockLocationType = location?.locationType,
                productVariantName = variant?.let { productDisplayName(product?.name, it.displayName) },
                productVariantSku = variant?.sku,
            )
        }
    }

    private fun withMovementDisplayContext(
        tenantId: UUID,
        movements: List<InventoryMovementDto>,
    ): List<InventoryMovementDto> {
        if (movements.isEmpty()) return movements
        val locations = stockLocationRepository.findAllByTenantIdAndIdIn(
            tenantId,
            movements.map(InventoryMovementDto::stockLocationId).toSet(),
        ).associateBy(StockLocationEntity::id)
        val variants = productVariantRepository.findAllByTenantIdAndIdIn(
            tenantId,
            movements.map(InventoryMovementDto::productVariantId).toSet(),
        ).associateBy { it.id }
        val variantNames = inventoryVariantNames(tenantId, variants.values)
        return movements.map { movement ->
            val location = locations[movement.stockLocationId]
            val variant = variants[movement.productVariantId]
            movement.copy(
                stockLocationName = location?.name,
                stockLocationType = location?.locationType,
                productVariantName = variant?.id?.let(variantNames::get),
                productVariantSku = variant?.sku,
            )
        }
    }

    private fun inventoryVariantNames(
        tenantId: UUID,
        variants: Collection<ProductVariantEntity>,
    ): Map<UUID, String> {
        val products = variants.map { it.productId }.distinct().chunked(100).flatMap {
            productRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        return variants.associate { variant ->
            variant.id to productDisplayName(products[variant.productId]?.name, variant.displayName)
        }
    }

    private fun validateMovement(command: InventoryMovementCommandDto) {
        if (
            command.signedQuantity == 0 ||
            command.unitCostSnapshot < BigDecimal.ZERO ||
            command.movementType !in MOVEMENT_TYPES ||
            command.idempotencyKey.isBlank()
        ) {
            throw BusinessException(ErrorCode.INVALID_INVENTORY_MOVEMENT)
        }
    }

    private fun weightedAverage(
        currentQuantity: Int,
        currentCost: BigDecimal,
        addedQuantity: Int,
        addedCost: BigDecimal,
    ): BigDecimal {
        val totalQuantity = currentQuantity + addedQuantity
        if (totalQuantity == 0) {
            return BigDecimal.ZERO.setScale(COST_SCALE)
        }
        val currentValue = currentCost.multiply(currentQuantity.toBigDecimal())
        val addedValue = addedCost.multiply(addedQuantity.toBigDecimal())
        return currentValue.add(addedValue)
            .divide(totalQuantity.toBigDecimal(), COST_SCALE, RoundingMode.HALF_UP)
    }

    private fun matches(
        existing: InventoryMovementEntity,
        command: InventoryMovementCommandDto,
    ): Boolean =
        existing.stockLocationId == command.stockLocationId &&
            existing.productVariantId == command.productVariantId &&
            existing.movementType == command.movementType &&
            existing.signedQuantity == command.signedQuantity &&
            existing.sourceType == command.sourceType &&
            existing.sourceId == command.sourceId &&
            existing.sourceLineId == command.sourceLineId &&
            existing.transferGroupId == command.transferGroupId &&
            existing.reversalOfInventoryMovementId == command.reversalOfInventoryMovementId

    companion object {
        const val ACTIVE_STATUS = "active"
        const val VEHICLE_LOCATION = "vehicle"
        const val CENTRAL_LOCATION = "central_warehouse"
        const val INSPECTION_LOCATION = "return_inspection"
        const val DISPOSED_LOCATION = "disposed"
        const val OPENING = "opening"
        const val PURCHASE_IN = "purchase_in"
        const val SUPPLIER_RETURN_OUT = "supplier_return_out"
        const val SUPPLY_OUT = "supply_out"
        const val SUPPLY_IN = "supply_in"
        const val SALE_OUT = "sale_out"
        const val SAMPLE_OUT = "sample_out"
        const val RETURN_PENDING_IN = "return_pending_in"
        const val RETURN_AVAILABLE_IN = "return_available_in"
        const val RETURN_DISPOSED_OUT = "return_disposed_out"
        const val ADJUSTMENT_IN = "adjustment_in"
        const val ADJUSTMENT_OUT = "adjustment_out"
        const val REVERSAL = "reversal"
        const val ADJUSTMENT_SOURCE = "inventory_adjustment"
        const val COST_SCALE = 4
        val MOVEMENT_TYPES = setOf(
            OPENING,
            PURCHASE_IN,
            SUPPLIER_RETURN_OUT,
            SUPPLY_OUT,
            SUPPLY_IN,
            SALE_OUT,
            SAMPLE_OUT,
            RETURN_PENDING_IN,
            RETURN_AVAILABLE_IN,
            RETURN_DISPOSED_OUT,
            ADJUSTMENT_IN,
            ADJUSTMENT_OUT,
            REVERSAL,
        )
    }
}
