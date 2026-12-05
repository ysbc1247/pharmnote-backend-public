package com.pharmacy.backend.inventory.count.service

import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.entity.AuditEventEntity
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.entity.ProductEntity
import com.pharmacy.backend.catalog.entity.ProductFamilyEntity
import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import com.pharmacy.backend.catalog.repository.ProductFamilyRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.count.dto.InventoryCountBatchDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountCommandDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountHistoryQueryDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountLineSnapshotDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountProductDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountVersionConflictDto
import com.pharmacy.backend.inventory.count.dto.OpeningCostSource
import com.pharmacy.backend.inventory.count.error.InventoryCountVersionConflictException
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.dto.StockLocationDto
import com.pharmacy.backend.inventory.entity.StockBalanceEntity
import com.pharmacy.backend.inventory.entity.StockLocationEntity
import com.pharmacy.backend.inventory.mapper.InventoryEntityMapper
import com.pharmacy.backend.inventory.repository.InventoryMovementRepository
import com.pharmacy.backend.inventory.repository.StockBalanceRepository
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Service
class InventoryCountService(
    private val objectMapper: ObjectMapper,
    private val auditEventRepository: AuditEventRepository,
    private val securityAuditService: SecurityAuditService,
    private val appUserRepository: AppUserRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val productFamilyRepository: ProductFamilyRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val inventoryEntityMapper: InventoryEntityMapper,
    private val stockBalanceRepository: StockBalanceRepository,
    private val inventoryMovementRepository: InventoryMovementRepository,
    private val supplierRepository: SupplierRepository,
    private val supplierProductMappingRepository: SupplierProductMappingRepository,
    private val supplierProductPriceRepository: SupplierProductPriceRepository,
    private val inventoryService: InventoryService,
    private val jpaInsertRepository: JpaInsertRepository,
    private val tenantService: TenantService,
    private val authorizationService: AuthorizationService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun listCountLocations(actor: ActorDto): List<StockLocationDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val user = appUserRepository.findByTenantIdAndId(actor.tenantId, actor.userId)
            ?.takeIf { it.status == InventoryService.ACTIVE_STATUS }
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val locations = linkedMapOf<UUID, StockLocationEntity>()
        if (AuthorizationService.SALES_REP_ROLE in actor.roles) {
            stockLocationRepository.findByTenantIdAndOwnerUserIdAndLocationTypeAndStatus(
                tenantId = actor.tenantId,
                ownerUserId = actor.userId,
                locationType = InventoryService.VEHICLE_LOCATION,
                status = InventoryService.ACTIVE_STATUS,
            )?.let { locations[it.id] = it }
        }
        if (user.centralInventoryCountEnabled || AuthorizationService.ADMIN_ROLE in actor.roles) {
            stockLocationRepository.findByTenantIdAndLocationTypeAndStatus(
                tenantId = actor.tenantId,
                locationType = InventoryService.CENTRAL_LOCATION,
                status = InventoryService.ACTIVE_STATUS,
            )?.let { locations[it.id] = it }
        }
        return locations.values.map(inventoryEntityMapper::toDto)
    }

    @Transactional(readOnly = true)
    fun listCountProducts(
        actor: ActorDto,
        stockLocationId: UUID,
        mode: String,
        supplierId: String?,
    ): List<InventoryCountProductDto> {
        val normalizedMode = mode.trim().lowercase()
        if (normalizedMode !in COUNT_MODES) throw invalidCount()
        val location = authorizedLocation(actor, stockLocationId, opening = normalizedMode == OPENING_MODE)
        val supplierFilter = parseSupplierFilter(actor, location, supplierId)
        val countEvents = countEvents(actor.tenantId, location.id)
        val auditVariantIds = countEvents.flatMap { event ->
            snapshotOrNull(event)?.lines.orEmpty().map(InventoryCountLineSnapshotDto::productVariantId)
        }
        val balances = stockBalanceRepository
            .findAllByTenantIdAndStockLocationId(actor.tenantId, location.id)
            .associateBy(StockBalanceEntity::productVariantId)
        val balanceVariantIds = balances.keys
        val movementVariantIds = inventoryMovementRepository.findDistinctProductVariantIds(
            actor.tenantId,
            location.id,
        )

        val variants = when (location.locationType) {
            InventoryService.VEHICLE_LOCATION -> {
                val active = productVariantRepository
                    .findAllByTenantIdAndActiveTrueOrderByDisplayOrderAsc(actor.tenantId)
                val historicalIds = (balanceVariantIds + movementVariantIds + auditVariantIds).toSet()
                val historical = if (historicalIds.isEmpty()) emptyList() else {
                    productVariantRepository.findAllByTenantIdAndIdIn(actor.tenantId, historicalIds)
                }
                (active + historical).distinctBy(ProductVariantEntity::id)
            }

            InventoryService.CENTRAL_LOCATION -> {
                val mappedProductIds = supplierProductMappingRepository.findWarehouseReceiptProductIds(
                    actor.tenantId,
                    supplierFilter,
                )
                val mapped = if (normalizedMode == OPENING_MODE && supplierFilter == null && AuthorizationService.ADMIN_ROLE in actor.roles) {
                    productVariantRepository.findAllByTenantIdAndActiveTrueOrderByDisplayOrderAsc(actor.tenantId)
                } else if (mappedProductIds.isEmpty()) emptyList() else {
                    productVariantRepository
                        .findAllByTenantIdAndProductIdInAndActiveTrueOrderByProductIdAscDisplayOrderAsc(
                            actor.tenantId,
                            mappedProductIds,
                        )
                }
                if (supplierFilter != null) {
                    mapped
                } else {
                    val historicalIds = (balanceVariantIds + movementVariantIds + auditVariantIds).toSet()
                    val historical = if (historicalIds.isEmpty()) emptyList() else {
                        productVariantRepository.findAllByTenantIdAndIdIn(actor.tenantId, historicalIds)
                    }
                    (mapped + historical).distinctBy(ProductVariantEntity::id)
                }
            }

            else -> throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        val selectableVariants = variants.filter(ProductVariantEntity::active)
        val initiallyConfirmed = countEvents.mapNotNull(::snapshotOrNull)
            .filter { it.operationType == OPENING_STOCK }
            .flatMap(InventoryCountBatchSnapshot::lines)
            .map(InventoryCountLineSnapshotDto::productVariantId)
            .toSet()
        val contexts = productContexts(actor.tenantId, selectableVariants)
        val openingCosts = if (normalizedMode == OPENING_MODE) {
            openingCosts(actor.tenantId, selectableVariants, balances)
        } else {
            emptyMap()
        }

        return selectableVariants.mapNotNull { variant ->
            val context = contexts[variant.id] ?: return@mapNotNull null
            val balance = balances[variant.id]
            InventoryCountProductDto(
                productFamilyId = context.family?.id,
                productFamilyName = context.family?.name,
                productId = context.product.id,
                productName = context.product.name,
                productVariantId = variant.id,
                productVariantName = variant.displayName,
                productVariantDisplayOrder = variant.displayOrder,
                productCategory = context.product.category,
                productVariantSku = variant.sku,
                hasStockBalance = balance != null,
                systemQuantity = balance?.quantity ?: 0,
                stockVersion = balance?.entityVersion ?: 0,
                initialCountConfirmed = variant.id in initiallyConfirmed,
                averagePurchaseUnitCost = balance?.averageCompanyCost,
                suggestedOpeningUnitCost = openingCosts[variant.id]?.unitCost,
                openingCostSource = openingCosts[variant.id]?.source,
                openingEligible = variant.id !in auditVariantIds && balance == null && variant.id !in movementVariantIds,
                openingBlockedReason = when {
                    variant.id in initiallyConfirmed -> "already_confirmed"
                    variant.id in auditVariantIds || balance != null || variant.id in movementVariantIds -> "existing_stock_or_history"
                    else -> null
                },
            )
        }.sortedWith(
            compareBy<InventoryCountProductDto>(
                { it.productFamilyName ?: it.productName },
                InventoryCountProductDto::productName,
                { it.productId.toString() },
                InventoryCountProductDto::productVariantDisplayOrder,
                InventoryCountProductDto::productVariantName,
                { it.productVariantId.toString() },
            ),
        )
    }

    @Transactional
    fun count(command: InventoryCountCommandDto): InventoryCountBatchDto {
        val operationType = command.operationType.trim().lowercase()
        val idempotencyKey = command.idempotencyKey.trim()
        val note = command.note?.trim()?.takeIf(String::isNotBlank)
        validateCommand(command, operationType, idempotencyKey)
        val location = authorizedLocation(command.actor, command.stockLocationId, opening = operationType == OPENING_STOCK)
        val payloadHash = payloadHash(command, operationType, note)

        auditEventRepository.acquireIdempotencyLock(
            command.actor.tenantId,
            COUNT_ACTION,
            idempotencyKey,
        )
        auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId,
            COUNT_ACTION,
            idempotencyKey,
        )?.let { existing ->
            if (existing.payloadHash != payloadHash || existing.entityId != location.id || existing.actorUserId != command.actor.userId) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return eventToBatch(existing)
        }

        // Serialize count batches even when a zero confirmation has no STB row to lock.
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, "inventory.count.location", location.id.toString())
        val variants = productVariantRepository.findAllForEntryUpdate(
            command.actor.tenantId,
            command.confirmedLines.map { it.productVariantId },
        )
        if (variants.size != command.confirmedLines.size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        if (variants.any { !it.active }) {
            throw BusinessException(ErrorCode.INVENTORY_COUNT_VARIANT_INACTIVE)
        }
        val variantsById = variants.associateBy(ProductVariantEntity::id)
        val contexts = productContexts(command.actor.tenantId, variants)
        if (contexts.size != variants.size) throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        val lockedBalances = stockBalanceRepository.findAllForUpdate(
            command.actor.tenantId,
            location.id,
            command.confirmedLines.map { it.productVariantId }.sortedBy(UUID::toString),
        ).associateBy(StockBalanceEntity::productVariantId)
        val conflicts = command.confirmedLines.mapNotNull { line ->
            val balance = lockedBalances[line.productVariantId]
            val currentVersion = balance?.entityVersion ?: 0
            if (line.stockVersion == currentVersion) null else {
                InventoryCountVersionConflictDto(
                    productVariantId = line.productVariantId,
                    requestedStockVersion = line.stockVersion,
                    currentStockVersion = currentVersion,
                    currentQuantity = balance?.quantity ?: 0,
                )
            }
        }
        if (conflicts.isNotEmpty()) throw InventoryCountVersionConflictException(conflicts)
        if (operationType == OPENING_STOCK && location.locationType == InventoryService.CENTRAL_LOCATION) {
            val historicalVariants = inventoryMovementRepository.findDistinctProductVariantIds(command.actor.tenantId, location.id).toSet() +
                countEvents(command.actor.tenantId, location.id).flatMap { snapshotOrNull(it)?.lines.orEmpty().map { line -> line.productVariantId } }
            if (command.confirmedLines.any { it.productVariantId in lockedBalances || it.productVariantId in historicalVariants }) {
                throw BusinessException(ErrorCode.INVENTORY_OPENING_NOT_ELIGIBLE)
            }
            // Reserve every virgin central slot, including explicit zero, in this transaction.
            // The canonical unique stock slot serializes a simultaneous first receipt; whichever
            // loses rolls back instead of confirming a stale count or changing newly arrived stock.
            // Existing vehicle zero-count behavior remains AUD-only.
            command.confirmedLines.sortedBy { it.productVariantId.toString() }.forEach { line ->
                jpaInsertRepository.insertAndFlush(StockBalanceEntity(
                    id = UUID.randomUUID(), tenantId = command.actor.tenantId, stockLocationId = location.id,
                    productVariantId = line.productVariantId, quantity = 0, averageUnitCost = ZERO_COST,
                    lastMovementAt = null, updatedAt = clock.instant(), entityVersion = 0,
                ))
            }
        }

        val openingCosts = if (operationType == OPENING_STOCK) {
            val defaultedVariantIds = command.confirmedLines
                .filter { it.unitCostSnapshot == null }
                .map { it.productVariantId }
                .toSet()
            openingCosts(
                command.actor.tenantId,
                variants.filter { it.id in defaultedVariantIds },
                lockedBalances,
            )
        } else {
            emptyMap()
        }

        val postedAt = clock.instant()
        val lineSnapshots = command.confirmedLines.sortedBy { it.productVariantId.toString() }.map { line ->
            val variant = variantsById.getValue(line.productVariantId)
            val context = contexts.getValue(line.productVariantId)
            val balance = lockedBalances[line.productVariantId]
            val systemQuantity = balance?.quantity ?: 0
            val unitCost = when (operationType) {
                OPENING_STOCK -> line.unitCostSnapshot
                    ?: openingCosts[variant.id]?.unitCost?.takeIf { it > BigDecimal.ZERO }
                    ?: if (line.countedQuantity == 0) ZERO_COST else throw invalidCount()
                CYCLE_COUNT -> null
                else -> throw invalidCount()
            }
            InventoryCountLineSnapshotDto(
                productFamilyId = context.family?.id,
                productFamilyName = context.family?.name,
                productId = context.product.id,
                productName = context.product.name,
                productVariantId = variant.id,
                productVariantName = variant.displayName,
                productVariantSku = variant.sku,
                systemQuantityAtCount = systemQuantity,
                countedQuantity = line.countedQuantity,
                differenceQuantity = line.countedQuantity - systemQuantity,
                stockVersionAtCount = line.stockVersion,
                unitCostSnapshot = unitCost,
            )
        }
        val snapshot = InventoryCountBatchSnapshot(
            stockLocationId = location.id,
            stockLocationType = location.locationType,
            stockLocationName = location.name,
            operationType = operationType,
            postedAt = postedAt,
            actorUserId = command.actor.userId,
            note = note,
            lines = lineSnapshots,
        )
        val event = securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = COUNT_ACTION,
                entityType = STOCK_LOCATION_TARGET,
                entityId = location.id,
                idempotencyKey = idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = location.id,
                metadata = buildMap {
                    put("stock_location_id", location.id.toString())
                    put("stock_location_type", location.locationType)
                    put("operation_type", operationType)
                    put("confirmed_line_count", lineSnapshots.size.toString())
                    put("changed_line_count", lineSnapshots.count { it.differenceQuantity != 0 }.toString())
                    put("confirmed_variant_ids", lineSnapshots.joinToString(",") { it.productVariantId.toString() })
                    put("snapshot", objectMapper.writeValueAsString(snapshot))
                    note?.let { put("note", it) }
                },
            ),
        )
        lineSnapshots.filter { it.differenceQuantity != 0 }.forEach { line ->
            val existingBalance = lockedBalances[line.productVariantId]
            val companyCost = line.unitCostSnapshot ?: existingBalance?.averageCompanyCost ?: ZERO_COST
            val internalCost = if (operationType == CYCLE_COUNT) {
                existingBalance?.averageInternalSupplyCost ?: ZERO_COST
            } else {
                companyCost
            }
            inventoryService.applyMovement(
                InventoryMovementCommandDto(
                    tenantId = command.actor.tenantId,
                    stockLocationId = location.id,
                    productVariantId = line.productVariantId,
                    movementType = when (operationType) {
                        OPENING_STOCK -> InventoryService.OPENING
                        CYCLE_COUNT -> if (line.differenceQuantity > 0) {
                            InventoryService.ADJUSTMENT_IN
                        } else {
                            InventoryService.ADJUSTMENT_OUT
                        }
                        else -> throw invalidCount()
                    },
                    signedQuantity = line.differenceQuantity,
                    unitCostSnapshot = companyCost,
                    internalSupplyUnitCostSnapshot = internalCost,
                    sourceType = COUNT_SOURCE,
                    sourceId = event.id,
                    sourceLineId = deterministicId("${event.id}:${line.productVariantId}"),
                    occurredAt = postedAt,
                    idempotencyKey = "count:${event.id}:${line.productVariantId}",
                    createdByUserId = command.actor.userId,
                    memo = note,
                ),
            )
        }
        return snapshot.toDto(event.id)
    }

    @Transactional(readOnly = true)
    fun history(query: InventoryCountHistoryQueryDto): PageResultDto<InventoryCountBatchDto> {
        authorizationService.requireAnyRole(
            query.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        if (query.from != null && query.to != null && query.from > query.to) throw invalidCount()
        val requestedType = query.locationType?.trim()?.lowercase()?.takeIf(String::isNotBlank)
        if (requestedType != null && requestedType !in COUNT_LOCATION_TYPES) throw invalidCount()
        val effectiveLocationId = when {
            query.stockLocationId != null -> {
                val location = authorizedLocation(query.actor, query.stockLocationId, history = true)
                if (requestedType != null && requestedType != location.locationType) throw invalidCount()
                location.id
            }

            requestedType == InventoryService.CENTRAL_LOCATION -> {
                val location = stockLocationRepository.findByTenantIdAndLocationTypeAndStatus(
                    query.actor.tenantId,
                    InventoryService.CENTRAL_LOCATION,
                    InventoryService.ACTIVE_STATUS,
                ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
                authorizedLocation(query.actor, location.id, history = true).id
            }

            AuthorizationService.ADMIN_ROLE !in query.actor.roles -> {
                val vehicle = stockLocationRepository
                    .findByTenantIdAndOwnerUserIdAndLocationTypeAndStatus(
                        query.actor.tenantId,
                        query.actor.userId,
                        InventoryService.VEHICLE_LOCATION,
                        InventoryService.ACTIVE_STATUS,
                    ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
                vehicle.id
            }

            else -> null
        }
        val zone = ZoneId.of(tenantService.getActiveTenant(query.actor.tenantId).timezone)
        val fromAt = query.from?.atStartOfDay(zone)?.toInstant()?.toString().orEmpty()
        val toAt = query.to?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.toString().orEmpty()
        val page = auditEventRepository.findInventoryCountHistory(
            tenantId = query.actor.tenantId,
            action = COUNT_ACTION,
            locationType = requestedType.orEmpty(),
            stockLocationId = effectiveLocationId?.toString().orEmpty(),
            fromAt = fromAt,
            toAt = toAt,
            pageable = PageRequest.of(query.page, query.size),
        )
        return PageResultDto(
            items = page.content.map(::eventToBatch),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun detail(actor: ActorDto, batchId: UUID): InventoryCountBatchDto {
        val event = auditEventRepository.findByTenantIdAndIdAndAction(
            actor.tenantId,
            batchId,
            COUNT_ACTION,
        ) ?: throw BusinessException(ErrorCode.INVENTORY_COUNT_BATCH_NOT_FOUND)
        authorizedLocation(actor, event.entityId, history = true)
        return eventToBatch(event)
    }

    private fun validateCommand(
        command: InventoryCountCommandDto,
        operationType: String,
        idempotencyKey: String,
    ) {
        if (
            operationType !in OPERATION_TYPES ||
            idempotencyKey.length !in 8..100 ||
            command.confirmedLines.isEmpty() ||
            command.confirmedLines.size > MAX_LINES ||
            command.confirmedLines.any { it.countedQuantity < 0 || it.stockVersion < 0 } ||
            command.confirmedLines.map { it.productVariantId }.toSet().size != command.confirmedLines.size ||
            (operationType == CYCLE_COUNT && command.confirmedLines.any { it.unitCostSnapshot != null }) ||
            command.confirmedLines.any { it.unitCostSnapshot != null && it.unitCostSnapshot < BigDecimal.ZERO }
        ) {
            throw invalidCount()
        }
    }

    private fun authorizedLocation(actor: ActorDto, stockLocationId: UUID, opening: Boolean = false, history: Boolean = false): StockLocationEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val location = stockLocationRepository.findByTenantIdAndId(actor.tenantId, stockLocationId)
            ?.takeIf { it.status == InventoryService.ACTIVE_STATUS }
            ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        when (location.locationType) {
            InventoryService.VEHICLE_LOCATION -> {
                if (
                    AuthorizationService.SALES_REP_ROLE !in actor.roles ||
                    location.ownerUserId != actor.userId
                ) {
                    throw BusinessException(ErrorCode.ACCESS_DENIED)
                }
            }

            InventoryService.CENTRAL_LOCATION -> {
                val user = appUserRepository.findByTenantIdAndId(actor.tenantId, actor.userId)
                    ?.takeIf { it.status == InventoryService.ACTIVE_STATUS }
                val admin = AuthorizationService.ADMIN_ROLE in actor.roles
                if (user == null || (opening && !admin) || (!opening && !(history && admin) && !user.centralInventoryCountEnabled)) {
                    throw BusinessException(ErrorCode.ACCESS_DENIED)
                }
            }

            else -> throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return location
    }

    private fun parseSupplierFilter(
        actor: ActorDto,
        location: StockLocationEntity,
        rawSupplierId: String?,
    ): UUID? {
        val supplied = rawSupplierId?.trim()?.takeIf(String::isNotBlank)
        if (location.locationType != InventoryService.CENTRAL_LOCATION) {
            if (supplied != null) throw invalidCount()
            return null
        }
        if (supplied == null || supplied.equals("all", ignoreCase = true)) return null
        val supplierId = runCatching { UUID.fromString(supplied) }.getOrElse { throw invalidCount() }
        supplierRepository.findByTenantIdAndId(actor.tenantId, supplierId)
            ?.takeIf { it.active && it.warehouseReceiptEnabled }
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        return supplierId
    }

    private fun countEvents(tenantId: UUID, locationId: UUID): List<AuditEventEntity> =
        auditEventRepository.findAllByTenantIdAndActionAndEntityTypeAndEntityIdOrderByOccurredAtDesc(
            tenantId,
            COUNT_ACTION,
            STOCK_LOCATION_TARGET,
            locationId,
        )

    private fun productContexts(
        tenantId: UUID,
        variants: List<ProductVariantEntity>,
    ): Map<UUID, ProductContext> {
        if (variants.isEmpty()) return emptyMap()
        val products = productRepository.findAllByTenantIdAndIdIn(
            tenantId,
            variants.map(ProductVariantEntity::productId).toSet(),
        ).associateBy(ProductEntity::id)
        val familyIds = products.values.mapNotNull(ProductEntity::productFamilyId).toSet()
        val families = if (familyIds.isEmpty()) emptyMap() else {
            productFamilyRepository.findAllByTenantIdAndIdIn(tenantId, familyIds)
                .associateBy(ProductFamilyEntity::id)
        }
        return variants.mapNotNull { variant ->
            val product = products[variant.productId] ?: return@mapNotNull null
            variant.id to ProductContext(
                product = product,
                family = product.productFamilyId?.let(families::get),
            )
        }.toMap()
    }

    private fun openingCosts(
        tenantId: UUID,
        variants: List<ProductVariantEntity>,
        balances: Map<UUID, StockBalanceEntity>,
    ): Map<UUID, OpeningCostSuggestion> {
        if (variants.isEmpty()) return emptyMap()
        val suggestions = mutableMapOf<UUID, OpeningCostSuggestion>()
        variants.forEach { variant ->
            balances[variant.id]?.averageCompanyCost?.takeIf { it > BigDecimal.ZERO }?.let {
                suggestions[variant.id] = OpeningCostSuggestion(it, OpeningCostSource.STOCK_AVERAGE)
            }
        }
        val productIds = variants.filter { it.id !in suggestions }
            .map(ProductVariantEntity::productId).toSet()
        if (productIds.isEmpty()) return suggestions
        val mappings = supplierProductMappingRepository.findActiveByProductIds(tenantId, productIds)
        if (mappings.isEmpty()) return suggestions
        val effectiveOn = LocalDate.now(
            clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
        )
        val mappingsById = mappings.associateBy { it.id }
        val supplierPrices = supplierProductPriceRepository.findAllEffectivePricesOnBusinessDate(
            tenantId,
            mappingsById.keys,
            effectiveOn,
        ).groupBy { mappingsById.getValue(it.supplierProductMappingId).productId }
            .mapNotNull { (productId, prices) ->
                val amounts = prices.map { it.purchaseBaseUnitPrice.stripTrailingZeros() }.distinct()
                amounts.singleOrNull()?.let { productId to it }
            }.toMap()
        variants.filter { it.id !in suggestions }.forEach { variant ->
            supplierPrices[variant.productId]?.let {
                suggestions[variant.id] = OpeningCostSuggestion(it, OpeningCostSource.SUPPLIER_PRICE)
            }
        }
        return suggestions
    }

    private data class OpeningCostSuggestion(
        val unitCost: BigDecimal,
        val source: OpeningCostSource,
    )

    private fun eventToBatch(event: AuditEventEntity): InventoryCountBatchDto =
        snapshotOrNull(event)?.toDto(event.id)
            ?: throw BusinessException(ErrorCode.INVENTORY_COUNT_BATCH_NOT_FOUND)

    private fun snapshotOrNull(event: AuditEventEntity): InventoryCountBatchSnapshot? =
        event.metadata["snapshot"]?.let { json ->
            runCatching {
                objectMapper.readValue(json, InventoryCountBatchSnapshot::class.java)
            }.getOrNull()
        }

    private fun payloadHash(
        command: InventoryCountCommandDto,
        operationType: String,
        note: String?,
    ): String {
        val canonicalLines = command.confirmedLines.sortedBy { it.productVariantId.toString() }
            .joinToString(";") { line ->
                listOf(
                    line.productVariantId,
                    line.countedQuantity,
                    line.stockVersion,
                    line.unitCostSnapshot?.stripTrailingZeros()?.toPlainString().orEmpty(),
                ).joinToString(":")
            }
        return hash("${command.stockLocationId}|$operationType|$canonicalLines|${note.orEmpty()}")
    }

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun deterministicId(value: String): UUID = UUID.nameUUIDFromBytes(
        value.toByteArray(StandardCharsets.UTF_8),
    )

    private fun invalidCount() = BusinessException(ErrorCode.INVENTORY_COUNT_INVALID)

    private data class ProductContext(
        val product: ProductEntity,
        val family: ProductFamilyEntity?,
    )

    companion object {
        const val OPENING_MODE = "opening"
        const val CYCLE_COUNT_MODE = "cycle_count"
        const val OPENING_STOCK = "opening_stock"
        const val CYCLE_COUNT = "cycle_count"
        const val COUNT_ACTION = "inventory.count.posted"
        const val COUNT_SOURCE = "inventory_count"
        const val STOCK_LOCATION_TARGET = "stock_location"
        const val MAX_LINES = 100
        val ZERO_COST: BigDecimal = BigDecimal.ZERO.setScale(InventoryService.COST_SCALE)
        val COUNT_MODES = setOf(OPENING_MODE, CYCLE_COUNT_MODE)
        val OPERATION_TYPES = setOf(OPENING_STOCK, CYCLE_COUNT)
        val COUNT_LOCATION_TYPES = setOf(
            InventoryService.VEHICLE_LOCATION,
            InventoryService.CENTRAL_LOCATION,
        )
    }
}

private data class InventoryCountBatchSnapshot(
    val stockLocationId: UUID,
    val stockLocationType: String,
    val stockLocationName: String,
    val operationType: String,
    val postedAt: java.time.Instant,
    val actorUserId: UUID,
    val note: String?,
    val lines: List<InventoryCountLineSnapshotDto>,
) {
    fun toDto(batchId: UUID) = InventoryCountBatchDto(
        batchId = batchId,
        stockLocationId = stockLocationId,
        stockLocationType = stockLocationType,
        stockLocationName = stockLocationName,
        operationType = operationType,
        confirmedLineCount = lines.size,
        changedLineCount = lines.count { it.differenceQuantity != 0 },
        postedAt = postedAt,
        actorUserId = actorUserId,
        note = note,
        lines = lines,
    )
}
