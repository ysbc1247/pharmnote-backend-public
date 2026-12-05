package com.pharmacy.backend.supplier.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.supplier.dto.CreateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.CreateSupplierProductPriceCommandDto
import com.pharmacy.backend.supplier.dto.SupplierDto
import com.pharmacy.backend.supplier.dto.SupplierProductMappingDto
import com.pharmacy.backend.supplier.dto.SupplierProductPriceDto
import com.pharmacy.backend.supplier.dto.UpdateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.UpsertSupplierProductCommandDto
import com.pharmacy.backend.supplier.entity.SupplierEntity
import com.pharmacy.backend.supplier.entity.SupplierProductMappingEntity
import com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity
import com.pharmacy.backend.supplier.mapper.SupplierEntityMapper
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SupplierService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val supplierRepository: SupplierRepository,
    private val supplierProductMappingRepository: SupplierProductMappingRepository,
    private val supplierProductPriceRepository: SupplierProductPriceRepository,
    private val productRepository: ProductRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val packUnitRepository: PackUnitRepository,
    private val appUserRepository: AppUserRepository,
    private val supplierEntityMapper: SupplierEntityMapper,
    private val authorizationService: AuthorizationService,
    private val productManagementAuthorization: com.pharmacy.backend.common.security.ProductManagementAuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
        courierDirectOnly: Boolean = false,
    ): PageResultDto<SupplierDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val supplierUserFilter = actor.userId.takeIf {
            actor.role == AuthorizationService.SUPPLIER_ROLE
        }
        if (courierDirectOnly && supplierUserFilter != null) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.ASC, "name", "id"),
        )
        val search = query.search?.trim()?.takeIf(String::isNotBlank)
        val suppliers = when {
            courierDirectOnly && search != null -> supplierRepository.searchCourierDirect(
                actor.tenantId,
                search,
                pageable,
            )
            courierDirectOnly ->
                supplierRepository.findAllByTenantIdAndActiveTrueAndCourierDirectEnabledTrue(
                    actor.tenantId,
                    pageable,
                )
            supplierUserFilter != null && search != null ->
                supplierRepository.searchBySupplierUser(
                    actor.tenantId,
                    supplierUserFilter,
                    search,
                    pageable,
                )
            supplierUserFilter != null ->
                supplierRepository.findAllByTenantIdAndSupplierUserId(
                    actor.tenantId,
                    supplierUserFilter,
                    pageable,
                )
            search != null -> supplierRepository.searchAll(
                actor.tenantId,
                search,
                pageable,
            )
            else -> supplierRepository.findAllByTenantId(actor.tenantId, pageable)
        }
        val supplierEntities = suppliers.content
        val mappingEntities = supplierEntities
            .map(SupplierEntity::id)
            .chunked(DETAIL_BATCH_SIZE)
            .flatMap { supplierIds ->
                supplierProductMappingRepository
                    .findAllByTenantIdAndSupplierIdInOrderBySupplierIdAscCreatedAtDesc(
                        actor.tenantId,
                        supplierIds,
                    )
            }
        val includePrices = actor.role != AuthorizationService.SALES_REP_ROLE || productManagementAuthorization.canManage(actor)
        val pricesByMappingId = if (includePrices) {
            mappingEntities
                .map(SupplierProductMappingEntity::id)
                .chunked(DETAIL_BATCH_SIZE)
                .flatMap { mappingIds ->
                    supplierProductPriceRepository
                        .findAllByTenantIdAndSupplierProductMappingIdInOrderBySupplierProductMappingIdAscEffectiveFromDesc(
                            actor.tenantId,
                            mappingIds,
                        )
                }
                .groupBy(SupplierProductPriceEntity::supplierProductMappingId)
        } else {
            emptyMap()
        }
        val mappingsBySupplierId = mappingEntities.groupBy(SupplierProductMappingEntity::supplierId)
        return PageResultDto(
            items = supplierEntities.map { supplier ->
                supplierEntityMapper.toDto(supplier).copy(
                    productMappings = mappingsBySupplierId[supplier.id]
                        .orEmpty()
                        .filter {
                            !courierDirectOnly || (it.active && it.courierDirectEnabled)
                        }
                        .map { mapping ->
                            supplierEntityMapper.toDto(mapping).copy(
                                prices = pricesByMappingId[mapping.id]
                                    .orEmpty()
                                    .map(supplierEntityMapper::toDto),
                            )
                        },
                )
            },
            page = suppliers.number,
            size = suppliers.size,
            totalElements = suppliers.totalElements,
            totalPages = suppliers.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, supplierId: UUID): SupplierDto {
        val supplier = getAuthorizedSupplier(actor, supplierId)
        val includePrices = actor.role != AuthorizationService.SALES_REP_ROLE || productManagementAuthorization.canManage(actor)
        val mappingEntities = supplierProductMappingRepository
            .findAllByTenantIdAndSupplierIdOrderByCreatedAtDesc(actor.tenantId, supplierId)
        val pricesByMappingId = if (includePrices) {
            mappingEntities
                .map(SupplierProductMappingEntity::id)
                .chunked(DETAIL_BATCH_SIZE)
                .flatMap { mappingIds ->
                    supplierProductPriceRepository
                        .findAllByTenantIdAndSupplierProductMappingIdInOrderBySupplierProductMappingIdAscEffectiveFromDesc(
                            actor.tenantId,
                            mappingIds,
                        )
                }
                .groupBy(SupplierProductPriceEntity::supplierProductMappingId)
        } else {
            emptyMap()
        }
        val mappings = mappingEntities.map { mapping ->
                supplierEntityMapper.toDto(mapping).copy(
                    prices = if (includePrices) {
                        pricesByMappingId[mapping.id]
                            .orEmpty()
                            .map(supplierEntityMapper::toDto)
                    } else {
                        emptyList()
                    },
                )
            }
        return supplierEntityMapper.toDto(supplier).copy(productMappings = mappings)
    }

    @Transactional
    fun create(command: CreateSupplierCommandDto): SupplierDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        command.supplierUserId?.let {
            requireActiveSupplierUser(command.actor.tenantId, it)
        }
        val now = clock.instant()
        val supplier = SupplierEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            code = command.code.trim(),
            name = command.name.trim(),
            businessRegistrationNumber = normalize(command.businessRegistrationNumber),
            contactName = normalize(command.contactName),
            phone = normalize(command.phone),
            email = normalize(command.email),
            address = normalize(command.address),
            active = true,
            courierDirectEnabled = command.courierDirectEnabled,
            notes = normalize(command.notes),
            supplierUserId = command.supplierUserId,
            status = ACTIVE_STATUS,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
        )
        jpaInsertRepository.insert(supplier)
        bindSupplierUser(
            command.actor.tenantId,
            supplier.id,
            command.supplierUserId,
            now,
        )
        audit(command.actor, BusinessAuditAction.SUPPLIER_CREATED, "supplier", supplier.id)
        return supplierEntityMapper.toDto(supplier)
    }

    @Transactional
    fun update(command: UpdateSupplierCommandDto): SupplierDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        val supplier = getSupplier(command.actor.tenantId, command.supplierId)
        requireVersion(supplier.entityVersion, command.versionToken)
        if (command.status != supplier.status) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        command.supplierUserId?.let {
            requireActiveSupplierUser(command.actor.tenantId, it)
        }
        supplier.name = command.name.trim()
        supplier.businessRegistrationNumber = normalize(command.businessRegistrationNumber)
        supplier.contactName = normalize(command.contactName)
        supplier.phone = normalize(command.phone)
        supplier.email = normalize(command.email)
        supplier.address = normalize(command.address)
        supplier.courierDirectEnabled = command.courierDirectEnabled
        supplier.notes = normalize(command.notes)
        val now = nextVersionInstant(supplier.entityVersion)
        bindSupplierUser(
            command.actor.tenantId,
            supplier.id,
            command.supplierUserId,
            now,
        )
        supplier.supplierUserId = command.supplierUserId
        touch(supplier, command.actor.userId, now)
        audit(
            command.actor,
            BusinessAuditAction.SUPPLIER_UPDATED,
            "supplier",
            supplier.id,
            mapOf("change_reason" to command.changeReason.trim()),
        )
        supplierRepository.flush()
        return supplierEntityMapper.toDto(supplier)
    }

    @Transactional
    fun changeStatus(
        actor: ActorDto,
        supplierId: UUID,
        status: String,
        versionToken: Long,
        changeReason: String,
    ): SupplierDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val supplier = getSupplier(actor.tenantId, supplierId)
        requireVersion(supplier.entityVersion, versionToken)
        if (supplier.status == status) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val before = supplier.status
        supplier.status = status
        supplier.active = status == ACTIVE_STATUS
        if (!supplier.active) {
            supplier.courierDirectEnabled = false
        }
        touch(supplier, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_UPDATED,
            "supplier",
            supplier.id,
            mapOf(
                "before_status" to before,
                "after_status" to status,
                "change_reason" to changeReason.trim(),
            ),
        )
        supplierRepository.flush()
        return supplierEntityMapper.toDto(supplier)
    }

    @Transactional
    fun changeCourierCapability(
        actor: ActorDto,
        supplierId: UUID,
        enabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val supplier = getSupplier(actor.tenantId, supplierId)
        requireVersion(supplier.entityVersion, versionToken)
        if (!supplier.active && enabled) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val before = supplier.courierDirectEnabled
        supplier.courierDirectEnabled = enabled
        touch(supplier, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_UPDATED,
            "supplier",
            supplier.id,
            mapOf(
                "before_courier_direct_enabled" to before.toString(),
                "after_courier_direct_enabled" to enabled.toString(),
                "change_reason" to changeReason.trim(),
            ),
        )
        supplierRepository.flush()
        return supplierEntityMapper.toDto(supplier)
    }

    @Transactional
    fun changeWarehouseReceiptCapability(
        actor: ActorDto,
        supplierId: UUID,
        enabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val supplier = getSupplier(actor.tenantId, supplierId)
        requireVersion(supplier.entityVersion, versionToken)
        if (!supplier.active && enabled) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val before = supplier.warehouseReceiptEnabled
        supplier.warehouseReceiptEnabled = enabled
        touch(supplier, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_UPDATED,
            "supplier",
            supplier.id,
            mapOf(
                "before_warehouse_receipt_enabled" to before.toString(),
                "after_warehouse_receipt_enabled" to enabled.toString(),
                "change_reason" to changeReason.trim(),
            ),
        )
        supplierRepository.flush()
        return supplierEntityMapper.toDto(supplier)
    }

    @Transactional
    fun changePurchaseCapabilities(
        actor: ActorDto,
        supplierId: UUID,
        supplierRequestEnabled: Boolean,
        directPurchaseEnabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val supplier = getSupplier(actor.tenantId, supplierId)
        requireVersion(supplier.entityVersion, versionToken)
        if (
            supplier.active &&
            !supplierRequestEnabled &&
            !directPurchaseEnabled
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val beforeRequest = supplier.supplierRequestEnabled
        val beforeDirect = supplier.directPurchaseEnabled
        supplier.supplierRequestEnabled = supplierRequestEnabled
        supplier.directPurchaseEnabled = directPurchaseEnabled
        touch(supplier, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_UPDATED,
            "supplier",
            supplier.id,
            mapOf(
                "before_supplier_request_enabled" to beforeRequest.toString(),
                "after_supplier_request_enabled" to supplierRequestEnabled.toString(),
                "before_direct_purchase_enabled" to beforeDirect.toString(),
                "after_direct_purchase_enabled" to directPurchaseEnabled.toString(),
                "change_reason" to changeReason.trim(),
            ),
        )
        supplierRepository.flush()
        return supplierEntityMapper.toDto(supplier)
    }

    @Transactional(readOnly = true)
    fun listProducts(actor: ActorDto, supplierId: UUID): List<SupplierProductMappingDto> {
        productManagementAuthorization.requireManage(actor)
        getSupplier(actor.tenantId, supplierId)
        return supplierProductMappingRepository
            .findAllByTenantIdAndSupplierIdOrderByCreatedAtDesc(actor.tenantId, supplierId)
            .map(supplierEntityMapper::toDto)
    }

    @Transactional(readOnly = true)
    fun getProduct(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
    ): SupplierProductMappingDto {
        productManagementAuthorization.requireManage(actor)
        getSupplier(actor.tenantId, supplierId)
        return supplierEntityMapper.toDto(getMapping(actor.tenantId, supplierId, mappingId))
    }

    @Transactional
    fun createProduct(command: UpsertSupplierProductCommandDto): SupplierProductMappingDto {
        productManagementAuthorization.requireManage(command.actor)
        getSupplier(command.actor.tenantId, command.supplierId)
        productRepository.findByTenantIdAndId(command.actor.tenantId, command.productId)
            ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        if (
            supplierProductMappingRepository.findByTenantIdAndSupplierIdAndProductId(
                command.actor.tenantId,
                command.supplierId,
                command.productId,
            ) != null
        ) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
        return upsertProduct(command.copy(status = ACTIVE_STATUS))
    }

    @Transactional
    fun updateProduct(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        supplierProductCode: String?,
        supplierProductName: String?,
        courierDirectEnabled: Boolean,
        status: String,
        versionToken: Long,
        changeReason: String,
    ): SupplierProductMappingDto {
        productManagementAuthorization.requireManage(actor)
        val mapping = getMapping(actor.tenantId, supplierId, mappingId)
        requireVersion(mapping.entityVersion, versionToken)
        mapping.supplierProductCode = normalize(supplierProductCode)
        mapping.supplierProductName = normalize(supplierProductName)
        mapping.courierDirectEnabled = courierDirectEnabled
        mapping.status = status
        mapping.active = status == ACTIVE_STATUS
        touch(mapping, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_PRODUCT_CREATED,
            "supplier_product_mapping",
            mapping.id,
            mapOf("operation" to "update", "change_reason" to changeReason.trim()),
        )
        supplierProductMappingRepository.flush()
        return supplierEntityMapper.toDto(mapping)
    }

    @Transactional
    fun reactivateProduct(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        changeReason: String,
        versionToken: Long,
    ): SupplierProductMappingDto {
        productManagementAuthorization.requireManage(actor)
        val mapping = getMapping(actor.tenantId, supplierId, mappingId)
        requireVersion(mapping.entityVersion, versionToken)
        if (mapping.status == ACTIVE_STATUS) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        mapping.status = ACTIVE_STATUS
        mapping.active = true
        touch(mapping, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_PRODUCT_CREATED,
            "supplier_product_mapping",
            mapping.id,
            mapOf("operation" to "reactivate", "change_reason" to changeReason.trim()),
        )
        supplierProductMappingRepository.flush()
        return supplierEntityMapper.toDto(mapping)
    }

    @Transactional
    fun changeProductCourierEligibility(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        enabled: Boolean,
        changeReason: String,
        versionToken: Long,
    ): SupplierProductMappingDto {
        productManagementAuthorization.requireManage(actor)
        val mapping = getMapping(actor.tenantId, supplierId, mappingId)
        requireVersion(mapping.entityVersion, versionToken)
        val before = mapping.courierDirectEnabled
        mapping.courierDirectEnabled = enabled
        touch(mapping, actor.userId)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_PRODUCT_CREATED,
            "supplier_product_mapping",
            mapping.id,
            mapOf(
                "before_courier_direct_enabled" to before.toString(),
                "after_courier_direct_enabled" to enabled.toString(),
                "change_reason" to changeReason.trim(),
            ),
        )
        supplierProductMappingRepository.flush()
        return supplierEntityMapper.toDto(mapping)
    }

    @Transactional
    fun upsertProduct(
        command: UpsertSupplierProductCommandDto,
    ): SupplierProductMappingDto {
        productManagementAuthorization.requireManage(command.actor)
        getSupplier(command.actor.tenantId, command.supplierId)
        productRepository.findByTenantIdAndId(command.actor.tenantId, command.productId)
            ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        val now = clock.instant()
        val existingMapping = supplierProductMappingRepository
            .findByTenantIdAndSupplierIdAndProductId(
                command.actor.tenantId,
                command.supplierId,
                command.productId,
            )
        val mapping = existingMapping
            ?.apply {
                supplierProductCode = normalize(command.supplierProductCode)
                supplierProductName = normalize(command.supplierProductName)
                courierDirectEnabled = command.courierDirectEnabled
                status = command.status
                active = command.status == ACTIVE_STATUS
                val versionInstant = nextVersionInstant(entityVersion, now)
                updatedAt = versionInstant
                entityVersion = versionInstant.toEpochMilli()
                updatedByUserId = command.actor.userId
            }
            ?: SupplierProductMappingEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                supplierId = command.supplierId,
                productId = command.productId,
                supplierProductCode = normalize(command.supplierProductCode),
                supplierProductName = normalize(command.supplierProductName),
                courierDirectEnabled = command.courierDirectEnabled,
                active = command.status == ACTIVE_STATUS,
                status = command.status,
                memo = null,
                createdByUserId = command.actor.userId,
                updatedByUserId = command.actor.userId,
                createdAt = now,
                updatedAt = now,
                entityVersion = 0,
            ).also(jpaInsertRepository::insert)
        audit(
            command.actor,
            BusinessAuditAction.SUPPLIER_PRODUCT_CREATED,
            "supplier_product_mapping",
            mapping.id,
        )
        return supplierEntityMapper.toDto(mapping)
    }

    @Transactional(readOnly = true)
    fun listPrices(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
    ): List<SupplierProductPriceDto> {
        productManagementAuthorization.requireManage(actor)
        getAuthorizedSupplier(actor, supplierId)
        getMapping(actor.tenantId, supplierId, mappingId)
        return supplierProductPriceRepository
            .findAllByTenantIdAndSupplierProductMappingIdOrderByEffectiveFromDesc(
                actor.tenantId,
                mappingId,
            )
            .map(supplierEntityMapper::toDto)
    }

    @Transactional
    fun changePrice(
        command: CreateSupplierProductPriceCommandDto,
    ): SupplierProductPriceDto {
        return insertPrice(command)
    }

    @Transactional
    fun schedulePrice(
        command: CreateSupplierProductPriceCommandDto,
    ): SupplierProductPriceDto {
        if (!command.effectiveFrom.isAfter(today(command.actor.tenantId))) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        return insertPrice(command)
    }

    private fun insertPrice(
        command: CreateSupplierProductPriceCommandDto,
    ): SupplierProductPriceDto {
        productManagementAuthorization.requireManage(command.actor)
        val mapping = getMapping(
            command.actor.tenantId,
            command.supplierId,
            command.mappingId,
        )
        val existing = activePrices(
            command.actor.tenantId,
            command.mappingId,
        )
        if (existing.any { it.effectiveFrom == command.effectiveFrom }) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
        }
        if (command.effectiveTo?.isBefore(command.effectiveFrom) == true) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val nextStart = existing.firstOrNull { it.effectiveFrom.isAfter(command.effectiveFrom) }
            ?.effectiveFrom
        if (nextStart != null && command.effectiveTo?.isAfter(nextStart.minusDays(1)) == true) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
        }
        val now = clock.instant()
        val price = SupplierProductPriceEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            supplierProductMappingId = command.mappingId,
            purchaseBaseUnitPrice = command.purchaseBaseUnitPrice,
            effectiveFrom = command.effectiveFrom,
            effectiveTo = command.effectiveTo ?: nextStart?.minusDays(1),
            status = ACTIVE_STATUS,
            createdAt = now,
            createdBy = command.actor.userId,
            updatedByUserId = command.actor.userId,
            changeReason = command.changeReason.trim(),
            updatedAt = now,
        )
        try {
            existing.lastOrNull { it.effectiveFrom.isBefore(command.effectiveFrom) }
                ?.let {
                    it.effectiveTo = command.effectiveFrom.minusDays(1)
                    it.updatedAt = now
                    it.updatedByUserId = command.actor.userId
                    supplierProductPriceRepository.saveAndFlush(it)
                }
            jpaInsertRepository.insertAndFlush(price)
        } catch (exception: DataIntegrityViolationException) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT, exception)
        }
        audit(
            command.actor,
            BusinessAuditAction.SUPPLIER_PRICE_CREATED,
            "supplier_product_price",
            price.id,
        )
        return supplierEntityMapper.toDto(price)
    }

    @Transactional(readOnly = true)
    fun getCurrentPrice(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
    ): SupplierProductPriceDto {
        productManagementAuthorization.requireManage(actor)
        getSupplier(actor.tenantId, supplierId)
        getMapping(actor.tenantId, supplierId, mappingId)
        return supplierProductPriceRepository.findEffectivePrice(
            actor.tenantId,
            mappingId,
            today(actor.tenantId),
        )?.let(supplierEntityMapper::toDto)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }

    @Transactional(readOnly = true)
    fun getPrice(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        priceId: UUID,
    ): SupplierProductPriceDto {
        productManagementAuthorization.requireManage(actor)
        getSupplier(actor.tenantId, supplierId)
        getMapping(actor.tenantId, supplierId, mappingId)
        return supplierProductPriceRepository.findByTenantIdAndId(actor.tenantId, priceId)
            ?.takeIf { it.supplierProductMappingId == mappingId }
            ?.let(supplierEntityMapper::toDto)
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }

    @Transactional
    fun updateFuturePrice(
        actor: ActorDto,
        supplierId: UUID,
        mappingId: UUID,
        priceId: UUID,
        purchaseBaseUnitPrice: BigDecimal,
        effectiveFrom: LocalDate,
        changeReason: String,
    ): SupplierProductPriceDto {
        productManagementAuthorization.requireManage(actor)
        getSupplier(actor.tenantId, supplierId)
        getMapping(actor.tenantId, supplierId, mappingId)
        val price = supplierProductPriceRepository.findByTenantIdAndId(actor.tenantId, priceId)
            ?.takeIf { it.supplierProductMappingId == mappingId }
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
        val today = today(actor.tenantId)
        if (!price.effectiveFrom.isAfter(today) || !effectiveFrom.isAfter(today)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val peers = activePrices(actor.tenantId, mappingId)
            .filter { it.id != price.id }
        if (peers.any { it.effectiveFrom == effectiveFrom }) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
        }
        price.purchaseBaseUnitPrice = purchaseBaseUnitPrice
        price.effectiveFrom = effectiveFrom
        price.changeReason = changeReason.trim()
        val ordered = (peers + price).sortedBy(SupplierProductPriceEntity::effectiveFrom)
        val now = clock.instant()
        ordered.forEachIndexed { index, item ->
            item.effectiveTo = ordered.getOrNull(index + 1)?.effectiveFrom?.minusDays(1)
            item.updatedAt = now
            item.updatedByUserId = actor.userId
        }
        supplierProductPriceRepository.saveAll(ordered)
        audit(
            actor,
            BusinessAuditAction.SUPPLIER_PRICE_CREATED,
            "supplier_product_price",
            price.id,
            mapOf("change_reason" to changeReason.trim(), "operation" to "future_update"),
        )
        return supplierEntityMapper.toDto(price)
    }

    private fun getAuthorizedSupplier(actor: ActorDto, supplierId: UUID): SupplierEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val supplier = getSupplier(actor.tenantId, supplierId)
        if (
            actor.role == AuthorizationService.SUPPLIER_ROLE &&
            appUserRepository.findByTenantIdAndId(actor.tenantId, actor.userId)
                ?.takeIf { it.status == ACTIVE_STATUS }?.supplierId != supplier.id
        ) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return supplier
    }

    private fun getSupplier(tenantId: UUID, supplierId: UUID): SupplierEntity =
        supplierRepository.findByTenantIdAndId(tenantId, supplierId)
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)

    private fun getMapping(
        tenantId: UUID,
        supplierId: UUID,
        mappingId: UUID,
    ): SupplierProductMappingEntity {
        val mapping = supplierProductMappingRepository.findByTenantIdAndId(tenantId, mappingId)
            ?: throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
        if (mapping.supplierId != supplierId) {
            throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
        }
        return mapping
    }

    private fun requireActiveSupplierUser(tenantId: UUID, userId: UUID) {
        appUserRepository.findByTenantIdAndId(tenantId, userId)
            ?.takeIf {
                it.status == ACTIVE_STATUS &&
                    it.role == AuthorizationService.SUPPLIER_ROLE
            }
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
    }

    private fun bindSupplierUser(
        tenantId: UUID,
        supplierId: UUID,
        supplierUserId: UUID?,
        now: java.time.Instant,
    ) {
        val currentlyBound = appUserRepository.findAllByTenantIdAndSupplierId(tenantId, supplierId)
        currentlyBound
            .filterNot { it.id == supplierUserId }
            .forEach {
                it.supplierId = null
                it.updatedAt = now
            }
        supplierUserId?.let { userId ->
            val user = appUserRepository.findByTenantIdAndId(tenantId, userId)
                ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
            user.supplierId = supplierId
            user.updatedAt = now
        }
        appUserRepository.flush()
    }

    private fun touch(
        supplier: SupplierEntity,
        actorId: UUID,
        now: java.time.Instant = nextVersionInstant(supplier.entityVersion),
    ) {
        supplier.updatedAt = now
        supplier.entityVersion = now.toEpochMilli()
        supplier.updatedByUserId = actorId
    }

    private fun touch(mapping: SupplierProductMappingEntity, actorId: UUID) {
        val now = nextVersionInstant(mapping.entityVersion)
        mapping.updatedAt = now
        mapping.entityVersion = now.toEpochMilli()
        mapping.updatedByUserId = actorId
    }

    private fun nextVersionInstant(
        currentVersion: Long,
        candidate: java.time.Instant = clock.instant(),
    ): java.time.Instant = java.time.Instant.ofEpochMilli(
        maxOf(candidate.toEpochMilli(), currentVersion + 1),
    )

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun audit(
        actor: ActorDto,
        action: BusinessAuditAction,
        entityType: String,
        entityId: UUID,
        metadata: Map<String, String> = emptyMap(),
    ) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = entityType,
                entityId = entityId,
                metadata = metadata,
            ),
        )
    }

    private fun activePrices(
        tenantId: UUID,
        mappingId: UUID,
    ): List<SupplierProductPriceEntity> = supplierProductPriceRepository
        .findAllByTenantIdAndSupplierProductMappingIdOrderByEffectiveFromDesc(
            tenantId,
            mappingId,
        )
        .filter { it.status == ACTIVE_STATUS }
        .sortedBy(SupplierProductPriceEntity::effectiveFrom)

    private fun today(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun requireVersion(current: Long, requested: Long) {
        if (current != requested) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
    }

    private companion object {
        const val ACTIVE_STATUS = "active"
        const val DETAIL_BATCH_SIZE = 100
    }
}
