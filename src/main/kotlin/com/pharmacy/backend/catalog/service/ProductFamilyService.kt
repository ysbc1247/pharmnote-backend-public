package com.pharmacy.backend.catalog.service

import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.dto.ProductFamilyChildDto
import com.pharmacy.backend.catalog.dto.ProductFamilyDto
import com.pharmacy.backend.catalog.entity.ProductEntity
import com.pharmacy.backend.catalog.entity.ProductFamilyEntity
import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import com.pharmacy.backend.catalog.mapper.CatalogEntityMapper
import com.pharmacy.backend.catalog.repository.ProductFamilyRepository
import com.pharmacy.backend.catalog.repository.ProductCategoryRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.tenant.service.TenantService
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
class ProductFamilyService(
    private val catalogMutationLock: com.pharmacy.backend.catalog.repository.CatalogMutationLockRepository,
    private val jpaInsertRepository: JpaInsertRepository,
    private val productFamilyRepository: ProductFamilyRepository,
    private val productCategoryRepository: ProductCategoryRepository,
    private val productRepository: ProductRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val catalogEntityMapper: CatalogEntityMapper,
    private val authorizationService: AuthorizationService,
    private val productManagementAuthorization: com.pharmacy.backend.common.security.ProductManagementAuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        query: String?,
        active: Boolean?,
        page: Int,
        size: Int,
    ): PageResultDto<ProductFamilyDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val result = productFamilyRepository.search(
            actor.tenantId,
            normalize(query) ?: "",
            active,
            PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "displayOrder", "name", "id")),
        )
        return PageResultDto(
            items = toDtos(actor.tenantId, result.content, productManagementAuthorization.canManage(actor)),
            page = result.number,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, familyId: UUID): ProductFamilyDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        return toDtos(actor.tenantId, listOf(requireFamily(actor.tenantId, familyId)), productManagementAuthorization.canManage(actor)).single()
    }

    @Transactional
    fun create(
        actor: ActorDto,
        familyCode: String?,
        name: String,
        categoryId: UUID?,
        displayOrder: Int,
        memo: String?,
        active: Boolean,
        products: List<Pair<UUID, Int>>,
    ): ProductFamilyDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        validateChildren(actor.tenantId, null, active, products)
        val now = clock.instant()
        val family = ProductFamilyEntity(
            id = UUID.randomUUID(),
            tenantId = actor.tenantId,
            familyCode = normalize(familyCode),
            name = name.trim(),
            categoryId = categoryId,
            category = requireActiveCategory(actor.tenantId, categoryId),
            displayOrder = displayOrder,
            memo = normalize(memo),
            active = active,
            createdByUserId = actor.userId,
            updatedByUserId = actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        try {
            jpaInsertRepository.insert(family)
            assignChildren(actor.tenantId, family.id, products)
        } catch (_: DataIntegrityViolationException) {
            throw BusinessException(ErrorCode.PRODUCT_FAMILY_CODE_DUPLICATE)
        }
        audit(actor, BusinessAuditAction.PRODUCT_FAMILY_CREATED, family.id, mapOf("after" to snapshot(family)))
        return toDto(actor.tenantId, family)
    }

    @Transactional
    fun update(
        actor: ActorDto,
        familyId: UUID,
        familyCode: String?,
        name: String,
        categoryId: UUID?,
        displayOrder: Int,
        memo: String?,
        entityVersion: Long,
        changeReason: String,
    ): ProductFamilyDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        val family = requireFamily(actor.tenantId, familyId)
        requireVersion(family, entityVersion)
        val before = snapshot(family)
        family.familyCode = normalize(familyCode)
        family.name = name.trim()
        family.categoryId = categoryId
        family.category = requireActiveCategory(actor.tenantId, categoryId)
        family.displayOrder = displayOrder
        family.memo = normalize(memo)
        family.updatedByUserId = actor.userId
        family.updatedAt = clock.instant()
        try {
            productFamilyRepository.flush()
        } catch (_: DataIntegrityViolationException) {
            throw BusinessException(ErrorCode.PRODUCT_FAMILY_CODE_DUPLICATE)
        }
        audit(
            actor,
            BusinessAuditAction.PRODUCT_FAMILY_UPDATED,
            family.id,
            mapOf("before" to before, "after" to snapshot(family), "change_reason" to changeReason.trim()),
        )
        return toDto(actor.tenantId, family)
    }

    @Transactional
    fun replaceChildren(
        actor: ActorDto,
        familyId: UUID,
        products: List<Pair<UUID, Int>>,
        entityVersion: Long,
        changeReason: String,
    ): ProductFamilyDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        val family = requireFamily(actor.tenantId, familyId)
        requireVersion(family, entityVersion)
        validateChildren(actor.tenantId, familyId, family.active, products)
        val before = childSnapshot(actor.tenantId, familyId)
        productRepository.findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(
            actor.tenantId,
            familyId,
        ).forEach {
            it.productFamilyId = null
            it.familyDisplayOrder = null
            it.updatedAt = clock.instant()
        }
        assignChildren(actor.tenantId, familyId, products)
        family.updatedByUserId = actor.userId
        family.updatedAt = clock.instant()
        audit(
            actor,
            BusinessAuditAction.PRODUCT_FAMILY_PRODUCTS_UPDATED,
            family.id,
            mapOf("before" to before, "after" to childSnapshot(actor.tenantId, familyId), "change_reason" to changeReason.trim()),
        )
        return toDto(actor.tenantId, family)
    }

    @Transactional
    fun deactivate(
        actor: ActorDto,
        familyId: UUID,
        entityVersion: Long,
        changeReason: String,
    ): ProductFamilyDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        val family = requireFamily(actor.tenantId, familyId)
        requireVersion(family, entityVersion)
        if (!family.active) throw BusinessException(ErrorCode.PRODUCT_FAMILY_INACTIVE)
        val before = snapshot(family)
        val childIds = productRepository
            .findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(
                actor.tenantId,
                familyId,
            )
            .onEach { product ->
                product.productFamilyId = null
                product.familyDisplayOrder = null
                product.updatedAt = clock.instant()
            }
            .map(ProductEntity::id)
        family.active = false
        family.updatedByUserId = actor.userId
        family.updatedAt = clock.instant()
        audit(
            actor,
            BusinessAuditAction.PRODUCT_FAMILY_DEACTIVATED,
            family.id,
            mapOf(
                "before" to before,
                "after" to snapshot(family),
                "ungrouped_product_ids" to childIds.joinToString(","),
                "change_reason" to changeReason.trim(),
            ),
        )
        return toDto(actor.tenantId, family)
    }

    private fun assignChildren(tenantId: UUID, familyId: UUID, products: List<Pair<UUID, Int>>) {
        val byId = productRepository.findAllByTenantIdAndIdIn(tenantId, products.map(Pair<UUID, Int>::first))
            .associateBy(ProductEntity::id)
        products.forEach { (productId, order) ->
            val product = byId.getValue(productId)
            product.productFamilyId = familyId
            product.familyDisplayOrder = order
            product.updatedAt = clock.instant()
        }
    }

    @Transactional
    fun appendChildren(actor: ActorDto, familyId: UUID, productIds: List<UUID>, changeReason: String): ProductFamilyDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        val family = productFamilyRepository.findForUpdate(actor.tenantId, familyId)
            ?: throw BusinessException(ErrorCode.PRODUCT_FAMILY_NOT_FOUND)
        val existing = productRepository.findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(actor.tenantId, familyId)
        val nextOrder = (existing.maxOfOrNull { it.familyDisplayOrder ?: 0 } ?: -1) + 1
        if (nextOrder < 0 || productIds.size > Int.MAX_VALUE - nextOrder) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val additions = productIds.mapIndexed { index, id -> id to nextOrder + index }
        validateChildren(actor.tenantId, familyId, false, additions)
        val before = childSnapshot(actor.tenantId, familyId)
        assignChildren(actor.tenantId, familyId, additions)
        family.updatedByUserId = actor.userId
        family.updatedAt = clock.instant()
        productRepository.flush()
        audit(actor, BusinessAuditAction.PRODUCT_FAMILY_PRODUCTS_UPDATED, familyId,
            mapOf("before" to before, "after" to childSnapshot(actor.tenantId, familyId), "change_reason" to changeReason.trim()))
        return toDto(actor.tenantId, family)
    }

    private fun validateChildren(
        tenantId: UUID,
        familyId: UUID?,
        active: Boolean,
        products: List<Pair<UUID, Int>>,
    ) {
        if (products.map(Pair<UUID, Int>::first).distinct().size != products.size) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
        val entities = productRepository.findAllByTenantIdAndIdIn(tenantId, products.map(Pair<UUID, Int>::first))
        if (entities.size != products.size) throw BusinessException(ErrorCode.PRODUCT_FAMILY_TENANT_MISMATCH)
        if (entities.any { it.productFamilyId != null && it.productFamilyId != familyId }) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
        if (active && entities.count { it.status == ACTIVE_STATUS } < 2) {
            throw BusinessException(ErrorCode.PRODUCT_FAMILY_MIN_ACTIVE_PRODUCTS_REQUIRED)
        }
    }

    private fun toDto(tenantId: UUID, family: ProductFamilyEntity): ProductFamilyDto {
        return toDtos(tenantId, listOf(family)).single()
    }

    private fun toDtos(tenantId: UUID, families: List<ProductFamilyEntity>, includeManagement: Boolean = true): List<ProductFamilyDto> {
        if (families.isEmpty()) return emptyList()
        val children = productRepository
            .findAllByTenantIdAndProductFamilyIdInOrderByProductFamilyIdAscFamilyDisplayOrderAscNameAsc(
                tenantId,
                families.map(ProductFamilyEntity::id),
            )
        val childrenByFamily = children.groupBy { requireNotNull(it.productFamilyId) }
        val variantsByProduct = if (children.isEmpty()) emptyMap() else productVariantRepository
            .findAllByTenantIdAndProductIdInOrderByProductIdAscDisplayNameAsc(tenantId, children.map(ProductEntity::id))
            .groupBy(ProductVariantEntity::productId)
        val pricesByProduct = if (children.isEmpty()) emptyMap() else productPriceRepository
            .findAllEffectivePrices(tenantId, children.map(ProductEntity::id), today(tenantId), DEFAULT_SALE_PRICE_TYPE)
            .groupBy { it.productId }
            .mapValues { (_, prices) -> prices.maxBy { it.effectiveFrom } }
        val categoryNames = productCategoryRepository.findAllByTenantIdAndIdIn(
            tenantId,
            families.mapNotNull(ProductFamilyEntity::categoryId).distinct(),
        ).associate { it.id to it.name }
        return families.map { family ->
            val familyChildren = childrenByFamily[family.id].orEmpty()
            ProductFamilyDto(
            id = family.id,
            familyCode = family.familyCode,
            name = family.name,
            categoryId = family.categoryId,
            categoryName = family.category,
            displayOrder = family.displayOrder,
            memo = family.memo,
            active = family.active,
            children = familyChildren.map { product ->
                ProductFamilyChildDto(
                    productId = product.id,
                    code = product.code,
                    name = product.name,
                    familyDisplayOrder = requireNotNull(product.familyDisplayOrder),
                    status = product.status,
                    variants = variantsByProduct[product.id].orEmpty().map(catalogEntityMapper::toDto),
                    currentDefaultSalePrice = pricesByProduct[product.id]?.let(catalogEntityMapper::toDto)?.let {
                        if (includeManagement) it else it.copy(changeReason = null)
                    },
                )
            },
            createdByUserId = family.createdByUserId,
            updatedByUserId = family.updatedByUserId,
            createdAt = family.createdAt,
            updatedAt = family.updatedAt,
            entityVersion = family.updatedAt.toEpochMilli(),
        )
        }
    }

    private fun requireFamily(tenantId: UUID, familyId: UUID) =
        productFamilyRepository.findByTenantIdAndId(tenantId, familyId)
            ?: throw BusinessException(ErrorCode.PRODUCT_FAMILY_NOT_FOUND)

    private fun requireVersion(family: ProductFamilyEntity, version: Long) {
        if (family.entityVersion != version) throw BusinessException(ErrorCode.CONFLICT)
    }

    private fun snapshot(family: ProductFamilyEntity) =
        "code=${family.familyCode};name=${family.name};order=${family.displayOrder};active=${family.active}"

    private fun childSnapshot(tenantId: UUID, familyId: UUID) = productRepository
        .findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(tenantId, familyId)
        .joinToString(",") { "${it.id}:${it.familyDisplayOrder}" }

    private fun normalize(value: String?) = value?.trim()?.takeIf(String::isNotBlank)

    private fun requireActiveCategory(tenantId: UUID, categoryId: UUID?): String? = categoryId?.let { id ->
        productCategoryRepository.findByTenantIdAndId(tenantId, id)
            ?.takeIf { it.active }
            ?.name
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }

    private fun today(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID, metadata: Map<String, String>) {
        securityAuditService.record(
            SecurityAuditCommandDto(actor.tenantId, actor.userId, action.code, "product_family", entityId, metadata),
        )
    }

    private companion object {
        const val ACTIVE_STATUS = "active"
        const val DEFAULT_SALE_PRICE_TYPE = "default_sale"
    }
}
