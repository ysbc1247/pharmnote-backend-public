package com.pharmacy.backend.catalog.service

import com.pharmacy.backend.common.validation.requireWholeWonProposalPrice
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.catalog.dto.CreatePackUnitCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPriceCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPricePeriodCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.PackUnitDto
import com.pharmacy.backend.catalog.dto.PackUnitChangePreviewDto
import com.pharmacy.backend.catalog.dto.ProductActivationPreviewDto
import com.pharmacy.backend.catalog.dto.ProductDto
import com.pharmacy.backend.catalog.dto.ProductDisplayChildDto
import com.pharmacy.backend.catalog.dto.ProductDisplayItemDto
import com.pharmacy.backend.catalog.dto.ProductPriceDto
import com.pharmacy.backend.catalog.dto.ProductVariantDto
import com.pharmacy.backend.catalog.dto.UpdateProductCommandDto
import com.pharmacy.backend.catalog.dto.UpdateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.UpdatePackUnitCommandDto
import com.pharmacy.backend.catalog.entity.PackUnitEntity
import com.pharmacy.backend.catalog.entity.ProductEntity
import com.pharmacy.backend.catalog.entity.ProductFamilyEntity
import com.pharmacy.backend.catalog.entity.ProductPriceEntity
import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import com.pharmacy.backend.catalog.mapper.CatalogEntityMapper
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductCategoryRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductFamilyRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.OffsetPageRequest
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.tenant.service.TenantService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.audit.dto.CatalogAuditSnapshotDto
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.security.MessageDigest
import tools.jackson.databind.ObjectMapper
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ProductService(
    private val catalogMutationLock: com.pharmacy.backend.catalog.repository.CatalogMutationLockRepository,
    private val jpaInsertRepository: JpaInsertRepository,
    private val productRepository: ProductRepository,
    private val productCategoryRepository: ProductCategoryRepository,
    private val productFamilyRepository: ProductFamilyRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val packUnitRepository: PackUnitRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val catalogEntityMapper: CatalogEntityMapper,
    private val authorizationService: AuthorizationService,
    private val productManagementAuthorization: com.pharmacy.backend.common.security.ProductManagementAuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val appUserRepository: AppUserRepository,
    private val clock: Clock,
    private val auditEventRepository: AuditEventRepository,
    private val objectMapper: ObjectMapper,
) {

    @Transactional(readOnly = true)
    fun list(actor: ActorDto, query: PageQueryDto): PageResultDto<ProductDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.ASC, "name", "id"),
        )
        val search = query.search?.trim()?.takeIf(String::isNotBlank)
        val products = if (search == null) {
            productRepository.findAllByTenantId(actor.tenantId, pageable)
        } else {
            productRepository.search(actor.tenantId, search, pageable)
        }
        val variants = if (products.isEmpty) {
            emptyList()
        } else {
            productVariantRepository
                .findAllByTenantIdAndProductIdInOrderByProductIdAscDisplayNameAsc(
                    actor.tenantId,
                    products.content.map(ProductEntity::id),
                )
        }
        val packUnitsByVariantId = loadPackUnitsByVariantId(actor.tenantId, variants)
        val variantsByProductId = variants.sortedWith(compareBy<ProductVariantEntity> { it.displayOrder }.thenBy { it.id })
            .groupBy(ProductVariantEntity::productId)
        val categoryNames = categoryNames(actor.tenantId, products.content.map(ProductEntity::categoryId))
        val businessDate = today(actor.tenantId)
        val currentPrices = products.content.map(ProductEntity::id).chunked(DETAIL_BATCH_SIZE).flatMap {
            productPriceRepository.findAllEffectivePrices(actor.tenantId, it, businessDate, DEFAULT_SALE_PRICE_TYPE)
        }.associateBy { it.productId }
        val creatorVisible = AuthorizationService.ADMIN_ROLE in actor.roles || AuthorizationService.SALES_REP_ROLE in actor.roles
        val authors = if (creatorVisible && products.content.isNotEmpty()) appUserRepository.findAllByTenantIdAndIdIn(
            actor.tenantId, products.content.map { it.createdByUserId }.distinct(),
        ).associate { it.id to it.displayName } else emptyMap()
        return PageResultDto(
            items = products.content.map { product ->
                catalogEntityMapper.toDto(product).copy(
                    createdByUserId = product.createdByUserId.takeIf { creatorVisible },
                    createdByUserName = authors[product.createdByUserId],
                    updatedByUserId = null,
                    updatedByUserName = null,
                    categoryName = categoryNames[product.categoryId],
                    defaultSalePrice = currentPrices[product.id]?.defaultAccountSalePrice ?: BigDecimal.ZERO,
                    dispatchUnitPrice = currentPrices[product.id]?.dispatchUnitPrice,
                    recommendedRetailPrice = currentPrices[product.id]?.recommendedRetailPrice,
                    hasCurrentDefaultSalePrice = product.id in currentPrices,
                    activationReady = isActivationReady(product, variantsByProductId[product.id].orEmpty(),
                        packUnitsByVariantId, product.id in currentPrices),
                    variants = variantsByProductId[product.id]
                        .orEmpty()
                        .map { variant ->
                            catalogEntityMapper.toDto(variant).copy(
                                packUnits = packUnitsByVariantId[variant.id]
                                    .orEmpty()
                                    .map(catalogEntityMapper::toDto),
                            )
                        },
                )
            },
            page = products.number,
            size = products.size,
            totalElements = products.totalElements,
            totalPages = products.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, productId: UUID): ProductDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val product = getProductEntity(actor.tenantId, productId)
        return toDetailedDto(product, actor)
    }

    @Transactional(readOnly = true)
    fun searchDisplay(actor: ActorDto, search: String?, size: Int, page: Int = 0): PageResultDto<ProductDisplayItemDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val normalized = search?.trim()?.takeIf(String::isNotBlank)
        val sort = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"))
        val offset = page.toLong() * size
        val familyPage = productFamilyRepository.search(
            actor.tenantId, normalized ?: "", true, OffsetPageRequest(offset, size, sort),
        )
        val independentPage = productRepository.searchIndependentDisplayProducts(
            actor.tenantId, normalized ?: "",
            OffsetPageRequest((offset - familyPage.totalElements).coerceAtLeast(0), size, sort),
        )
        val families = familyPage.content
        val independent = independentPage.content.take(size - families.size)
        val familyProducts = if (families.isEmpty()) emptyList() else productRepository
            .findAllByTenantIdAndProductFamilyIdInOrderByProductFamilyIdAscFamilyDisplayOrderAscNameAsc(
                actor.tenantId,
                families.map { it.id },
            )
        val allProducts = (familyProducts + independent).distinctBy(ProductEntity::id)
        val categoryNames = categoryNames(
            actor.tenantId,
            families.mapNotNull(ProductFamilyEntity::categoryId) + allProducts.map(ProductEntity::categoryId),
        )
        val variantsByProduct = allProducts.map(ProductEntity::id).chunked(100).flatMap {
            productVariantRepository.findAllByTenantIdAndProductIdInOrderByProductIdAscDisplayNameAsc(actor.tenantId, it)
        }.groupBy(ProductVariantEntity::productId)
        val date = today(actor.tenantId)
        val pricesByProduct = allProducts.map(ProductEntity::id).chunked(100).flatMap {
            productPriceRepository.findAllEffectivePrices(actor.tenantId, it, date, DEFAULT_SALE_PRICE_TYPE)
        }.groupBy { it.productId }
            .mapValues { (_, prices) -> prices.maxBy { it.effectiveFrom } }
        fun children(products: List<ProductEntity>) = products.flatMap { product ->
            val price = pricesByProduct[product.id]
            variantsByProduct[product.id].orEmpty().filter(ProductVariantEntity::active).map { variant ->
                ProductDisplayChildDto(
                    productId = product.id,
                    productCode = product.code,
                    productName = product.name,
                    productNameAbbr = product.productNameAbbr,
                    productVariantId = variant.id,
                    variantCode = variant.variantCode?.trim()?.takeIf(String::isNotBlank) ?: variant.sku,
                    variantName = variant.variantName?.trim()?.takeIf(String::isNotBlank) ?: variant.displayName,
                    recommendedPrice = price?.defaultAccountSalePrice,
                    priceSource = price?.let { DEFAULT_SALE_PRICE_TYPE },
                    priceEffectiveFrom = price?.effectiveFrom,
                    salesIncrementQuantity = variant.salesIncrementQuantity,
                    sellable = product.status == ACTIVE_STATUS && variant.status == ACTIVE_STATUS && price != null,
                )
            }
        }
        val familyItems = families.map { family ->
            val products = familyProducts.filter { it.productFamilyId == family.id }
            val matchedChild = normalized?.let { term ->
                children(products).firstOrNull {
                    it.productName.contains(term, ignoreCase = true) ||
                        it.productNameAbbr?.contains(term, ignoreCase = true) == true ||
                        it.variantName.contains(term, ignoreCase = true) ||
                        it.variantCode?.contains(term, ignoreCase = true) == true
                }
            }
            ProductDisplayItemDto(
                displayItemType = "family",
                productFamilyId = family.id,
                productId = null,
                displayName = family.name,
                categoryName = family.categoryId?.let(categoryNames::get),
                priceDisplayMode = "type_selector",
                childMatchHint = matchedChild?.let { "${it.variantName} 일치" },
                children = children(products),
            )
        }
        val productItems = independent.map { product ->
            ProductDisplayItemDto(
                displayItemType = "product",
                productFamilyId = null,
                productId = product.id,
                displayName = product.productNameAbbr ?: product.name,
                categoryName = categoryNames[product.categoryId],
                priceDisplayMode = "main_card",
                childMatchHint = null,
                children = children(listOf(product)),
            )
        }
        val totalElements = familyPage.totalElements + independentPage.totalElements
        return PageResultDto(
            items = familyItems + productItems,
            page = page,
            size = size,
            totalElements = totalElements,
            totalPages = ((totalElements + size - 1) / size).toInt(),
        )
    }

    @Transactional
    fun create(command: CreateProductCommandDto): ProductDto {
        productManagementAuthorization.requireManage(command.actor)
        catalogMutationLock.acquire(command.actor.tenantId)
        requireWholeWonProposalPrice(command.defaultSalePrice)
        val now = clock.instant()
        val productId = UUID.randomUUID()
        val product = ProductEntity(
            id = productId,
            tenantId = command.actor.tenantId,
            code = "P-${productId.toString().replace("-", "").uppercase()}",
            name = command.name.trim(),
            productNameAbbr = command.productNameAbbr?.trim()?.takeIf(String::isNotBlank),
            manufacturerName = null,
            categoryId = command.categoryId,
            category = requireActiveCategory(command.actor.tenantId, command.categoryId),
            productFamilyId = command.productFamilyId,
            familyDisplayOrder = command.familyDisplayOrder,
            defaultSalePrice = command.defaultSalePrice,
            taxType = DEFAULT_TAX_TYPE,
            status = INACTIVE_STATUS,
            baseUnitCode = command.baseUnitCode.trim().uppercase(),
            memo = command.memo?.trim()?.takeIf(String::isNotBlank),
            active = false,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        validateFamily(command.actor.tenantId, command.productFamilyId, command.familyDisplayOrder)
        jpaInsertRepository.insert(product)
        audit(command.actor, BusinessAuditAction.PRODUCT_CREATED, "product", product.id, after=snapshot(product))
        insertPrice(
            CreateProductPriceCommandDto(
                actor = command.actor,
                productId = product.id,
                unitPrice = command.defaultSalePrice,
                priceType = DEFAULT_SALE_PRICE_TYPE,
                effectiveFrom = today(command.actor.tenantId),
                effectiveTo = null,
                changeReason = command.priceChangeReason,
            ),
        )
        productRepository.flush()
        return toDetailedDto(product, command.actor)
    }

    @Transactional
    fun update(command: UpdateProductCommandDto): ProductDto {
        productManagementAuthorization.requireManage(command.actor)
        catalogMutationLock.acquire(command.actor.tenantId)
        val product = getProductEntity(command.actor.tenantId, command.productId)
        requireVersion(product.updatedAt.toEpochMilli(), command.versionToken)
        val auditBefore = snapshot(product)
        command.memo?.let { product.memo = it.trim().takeIf(String::isNotBlank) }
        product.name = command.name.trim()
        product.productNameAbbr = command.productNameAbbr?.trim()?.takeIf(String::isNotBlank)
        product.manufacturerName = command.manufacturerName?.trim()?.takeIf(String::isNotBlank)
        product.categoryId = command.categoryId
        product.category = requireActiveCategory(command.actor.tenantId, command.categoryId)
        validateFamily(command.actor.tenantId, command.productFamilyId, command.familyDisplayOrder)
        if (product.active && product.productFamilyId != null && product.productFamilyId != command.productFamilyId) {
            val previousFamily = productFamilyRepository.findByTenantIdAndId(command.actor.tenantId, product.productFamilyId!!)
            if (previousFamily?.active == true && productRepository
                .findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(command.actor.tenantId,previousFamily.id)
                .count { it.id != product.id && it.active } < 2) {
                throw BusinessException(ErrorCode.PRODUCT_FAMILY_MIN_ACTIVE_PRODUCTS_REQUIRED)
            }
        }
        product.productFamilyId = command.productFamilyId
        product.familyDisplayOrder = command.familyDisplayOrder
        product.taxType = command.taxType
        if (product.status != command.status) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        product.updatedByUserId = command.actor.userId
        product.updatedAt = clock.instant()
        audit(
            command.actor,
            BusinessAuditAction.PRODUCT_UPDATED,
            "product",
            product.id,
            mapOf("change_reason" to command.changeReason.trim()),
            before=auditBefore,after=snapshot(product),
        )
        productRepository.flush()
        return toDetailedDto(product, command.actor)
    }

    @Transactional(readOnly = true)
    fun listVariants(actor: ActorDto, productId: UUID): List<ProductVariantDto> {
        get(actor, productId)
        return productVariantRepository
            .findAllByTenantIdAndProductIdOrderByDisplayName(actor.tenantId, productId)
            .sortedWith(compareBy<ProductVariantEntity> { it.displayOrder }.thenBy { it.id })
            .map(catalogEntityMapper::toDto)
    }

    @Transactional(readOnly = true)
    fun getVariant(actor: ActorDto, productId: UUID, variantId: UUID): ProductVariantDto {
        get(actor, productId)
        val variant = getVariantEntity(actor.tenantId, productId, variantId)
        return catalogEntityMapper.toDto(variant).copy(
            packUnits = packUnitRepository
                .findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
                    actor.tenantId,
                    variantId,
                )
                .sortedWith(compareBy<PackUnitEntity> { it.displayOrder }.thenBy { it.id })
                .map(catalogEntityMapper::toDto),
        )
    }

    @Transactional(readOnly = true)
    fun listPackUnits(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
    ): List<PackUnitDto> {
        getVariant(actor, productId, variantId)
        return packUnitRepository
            .findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
                actor.tenantId,
                variantId,
            )
            .sortedWith(compareBy<PackUnitEntity> { it.displayOrder }.thenBy { it.id })
                .map(catalogEntityMapper::toDto)
    }

    @Transactional(readOnly = true)
    fun getPackUnit(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        packUnitId: UUID,
    ): PackUnitDto {
        getVariant(actor, productId, variantId)
        return catalogEntityMapper.toDto(
            getPackUnitEntity(actor.tenantId, variantId, packUnitId),
        )
    }

    @Transactional(readOnly = true)
    fun previewActivation(
        actor: ActorDto,
        productId: UUID,
        requestedStatus: String,
    ): ProductActivationPreviewDto {
        productManagementAuthorization.requireManage(actor)
        getProductEntity(actor.tenantId, productId)
        if (requestedStatus != ACTIVE_STATUS) {
            return ProductActivationPreviewDto(
                productId = productId,
                requestedStatus = requestedStatus,
                activeVariantCount = 0,
                variantIdsMissingBasePackUnit = emptyList(),
                hasCurrentDefaultSalePrice = true,
                canChange = true,
                blockers = emptyList(),
            )
        }
        val activeVariants = productVariantRepository
            .findAllByTenantIdAndProductIdOrderByDisplayName(actor.tenantId, productId)
            .filter { it.status == ACTIVE_STATUS }
        val packUnitsByVariant = packUnitRepository
            .findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
                actor.tenantId,
                activeVariants.map(ProductVariantEntity::id),
            )
            .filter { it.status == ACTIVE_STATUS }
            .groupBy(PackUnitEntity::productVariantId)
        val missingBasePack = activeVariants
            .filter { variant ->
                packUnitsByVariant[variant.id].orEmpty().none {
                    it.conversionQuantity == 1
                }
            }
            .map(ProductVariantEntity::id)
        val today = today(actor.tenantId)
        val hasCurrentPrice = productPriceRepository.findEffectivePrice(
            actor.tenantId,
            productId,
            today,
            DEFAULT_SALE_PRICE_TYPE,
        ) != null
        val blockers = buildList {
            if (activeVariants.isEmpty()) add("active_variant_required")
            if (missingBasePack.isNotEmpty()) add("base_pack_unit_required")
            if (!hasCurrentPrice) add("current_default_sale_price_required")
        }
        return ProductActivationPreviewDto(
            productId = productId,
            requestedStatus = requestedStatus,
            activeVariantCount = activeVariants.size,
            variantIdsMissingBasePackUnit = missingBasePack,
            hasCurrentDefaultSalePrice = hasCurrentPrice,
            canChange = blockers.isEmpty(),
            blockers = blockers,
        )
    }

    @Transactional
    fun changeActivation(
        actor: ActorDto,
        productId: UUID,
        status: String,
        changeReason: String,
        versionToken: Long,
    ): ProductDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        val preview = previewActivation(actor, productId, status)
        if (!preview.canChange) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val product = getProductEntity(actor.tenantId, productId)
        requireVersion(product.updatedAt.toEpochMilli(), versionToken)
        val auditBefore = snapshot(product)
        val familyId = product.productFamilyId
        if (status == INACTIVE_STATUS && familyId != null) {
            val family = productFamilyRepository.findByTenantIdAndId(
                actor.tenantId,
                familyId,
            )
            if (family?.active == true) {
                val activeSiblingCount = productRepository
                    .findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(
                        actor.tenantId,
                        family.id,
                    )
                    .count { it.id != product.id && it.status == ACTIVE_STATUS }
                if (activeSiblingCount < 2) {
                    throw BusinessException(ErrorCode.PRODUCT_FAMILY_MIN_ACTIVE_PRODUCTS_REQUIRED)
                }
            }
        }
        val before = product.status
        product.status = status
        product.active = status == ACTIVE_STATUS
        product.updatedByUserId = actor.userId
        product.updatedAt = clock.instant()
        audit(
            actor,
            BusinessAuditAction.PRODUCT_UPDATED,
            "product",
            productId,
            mapOf(
                "before_status" to before,
                "after_status" to status,
                "change_reason" to changeReason.trim(),
            ),
            before=auditBefore,after=snapshot(product),
        )
        productRepository.flush()
        return toDetailedDto(product, actor)
    }

    @Transactional
    fun changeVariantStatus(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        status: String,
        changeReason: String,
        versionToken: Long,
    ): ProductVariantDto {
        productManagementAuthorization.requireManage(actor)
        catalogMutationLock.acquire(actor.tenantId)
        getProductEntity(actor.tenantId, productId)
        val variant = getVariantEntity(actor.tenantId, productId, variantId)
        requireVersion(variant.updatedAt.toEpochMilli(), versionToken)
        val auditBefore = snapshot(variant)
        if (status == ACTIVE_STATUS) {
            val hasBasePack = packUnitRepository
                .findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
                    actor.tenantId,
                    variantId,
                )
                .any {
                    it.status == ACTIVE_STATUS &&
                        it.conversionQuantity == 1
                }
            if (!hasBasePack) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        } else {
            val product = getProductEntity(actor.tenantId, productId)
            if (product.status == ACTIVE_STATUS) {
                val hasOtherActiveVariant = productVariantRepository
                    .findAllByTenantIdAndProductIdOrderByDisplayName(actor.tenantId, productId)
                    .any { it.id != variantId && it.status == ACTIVE_STATUS }
                if (!hasOtherActiveVariant) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            }
        }
        val before = variant.status
        variant.status = status
        variant.active = status == ACTIVE_STATUS
        variant.updatedByUserId = actor.userId
        variant.updatedAt = clock.instant()
        audit(
            actor,
            BusinessAuditAction.VARIANT_UPDATED,
            "product_variant",
            variant.id,
            mapOf(
                "before_status" to before,
                "after_status" to status,
                "change_reason" to changeReason.trim(),
            ),
            before=auditBefore,after=snapshot(variant),
        )
        productVariantRepository.flush()
        return catalogEntityMapper.toDto(variant)
    }

    @Transactional(readOnly = true)
    fun previewPackUnitChange(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        packUnitId: UUID,
        conversionQuantity: Int,
    ): PackUnitChangePreviewDto {
        productManagementAuthorization.requireManage(actor)
        getVariantEntity(actor.tenantId, productId, variantId)
        val packUnit = getPackUnitEntity(actor.tenantId, variantId, packUnitId)
        val canChange = conversionQuantity > 0
        val multiplier = BigDecimal(conversionQuantity)
            .divide(BigDecimal(packUnit.conversionQuantity), 4, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        return PackUnitChangePreviewDto(
            productId = productId,
            productVariantId = variantId,
            packUnitId = packUnitId,
            currentConversionQuantity = packUnit.conversionQuantity,
            proposedConversionQuantity = conversionQuantity,
            conversionMultiplier = multiplier,
            historicalTransactionsRemainUnchanged = true,
            canChange = canChange,
        )
    }

    @Transactional
    fun changePackUnitConversion(
        actor: ActorDto,
        productId: UUID,
        variantId: UUID,
        packUnitId: UUID,
        conversionQuantity: Int,
        changeReason: String,
        versionToken: Long,
    ): PackUnitDto {
        val preview = previewPackUnitChange(
            actor,
            productId,
            variantId,
            packUnitId,
            conversionQuantity,
        )
        if (!preview.canChange) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val packUnit = getPackUnitEntity(actor.tenantId, variantId, packUnitId)
        requireVersion(packUnit.updatedAt.toEpochMilli(), versionToken)
        val auditBefore = snapshot(packUnit)
        val before = packUnit.conversionQuantity
        packUnit.conversionQuantity = conversionQuantity
        packUnit.updatedByUserId = actor.userId
        packUnit.updatedAt = clock.instant()
        audit(
            actor,
            BusinessAuditAction.PACK_UNIT_UPDATED,
            "product_pack_unit",
            packUnit.id,
            mapOf(
                "before_conversion_quantity" to before.toString(),
                "after_conversion_quantity" to conversionQuantity.toString(),
                "change_reason" to changeReason.trim(),
            ),
            before=auditBefore,after=snapshot(packUnit),
        )
        packUnitRepository.flush()
        return catalogEntityMapper.toDto(packUnit)
    }

    @Transactional
    fun addVariant(command: CreateProductVariantCommandDto): ProductVariantDto {
        productManagementAuthorization.requireManage(command.actor)
        catalogMutationLock.acquire(command.actor.tenantId)
        val product = getProductEntity(command.actor.tenantId, command.productId)
        val payloadHash = command.idempotencyKey?.let { key ->
            if (key.isBlank()) throw BusinessException(ErrorCode.VALIDATION_FAILED)
            val hash = MessageDigest.getInstance("SHA-256").digest(objectMapper.writeValueAsBytes(listOf(
                command.productId, command.variantName, command.displayName, command.specificationText,
                command.barcode, command.baseUnit, command.salesIncrementQuantity, command.sizeOption, command.displayOrder,
            ))).joinToString("") { "%02x".format(it) }
            val action = BusinessAuditAction.VARIANT_CREATED.code
            auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, action, key)
            auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(command.actor.tenantId, action, key)?.let { existing ->
                if (existing.actorUserId != command.actor.userId || existing.payloadHash != hash) {
                    throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                }
                return objectMapper.readValue(existing.metadata.getValue("result"), ProductVariantDto::class.java)
            }
            hash
        }
        requireCanonicalBaseUnit(product, command.baseUnit)
        requireDisplayOrder(command.displayOrder)
        val now = clock.instant()
        val variantId = UUID.randomUUID()
        val variantCode = "V-" + variantId.toString().replace("-", "").uppercase()
        val variant = ProductVariantEntity(
            id = variantId,
            tenantId = command.actor.tenantId,
            productId = command.productId,
            sku = variantCode,
            variantCode = variantCode,
            variantName = command.variantName?.trim()?.takeIf(String::isNotBlank) ?: command.displayName.trim(),
            displayName = command.displayName.trim(),
            specificationText = command.specificationText?.trim()?.takeIf(String::isNotBlank),
            barcode = command.barcode?.trim()?.takeIf(String::isNotBlank),
            baseUnit = command.baseUnit.trim(),
            salesIncrementQuantity = command.salesIncrementQuantity,
            status = ACTIVE_STATUS,
            sizeOption = command.sizeOption?.trim()?.takeIf(String::isNotBlank),
            displayOrder = command.displayOrder ?: 0,
            active = true,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(variant)
        val result = catalogEntityMapper.toDto(variant)
        audit(command.actor, BusinessAuditAction.VARIANT_CREATED, "product_variant", variant.id,
            metadata = if (command.idempotencyKey != null) mapOf("result" to objectMapper.writeValueAsString(result)) else emptyMap(),
            after = snapshot(variant), idempotencyKey = command.idempotencyKey, payloadHash = payloadHash)
        return result
    }

    @Transactional
    fun addPackUnit(command: CreatePackUnitCommandDto): PackUnitDto {
        productManagementAuthorization.requireManage(command.actor)
        val variant = productVariantRepository.findForUpdate(
            command.actor.tenantId,
            command.productVariantId,
        ) ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        if (variant.productId != command.productId) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        requireDisplayOrder(command.displayOrder)
        val purchaseEnabled = command.purchaseEnabled ?: true
        if (command.defaultPurchase && !purchaseEnabled) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val unitCode = normalizedPackCode(command.unitCode
            ?: packUnitCode(command.name, command.conversionQuantity, variant.baseUnit))
        requireUniquePackCode(command.actor.tenantId, variant.id, unitCode)
        if (command.defaultPurchase) {
            packUnitRepository.findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
                command.actor.tenantId,
                command.productVariantId,
            ).filter { it.defaultPurchase && it.status == ACTIVE_STATUS }
                .forEach {
                    it.defaultPurchase = false
                    it.updatedAt = clock.instant()
                }
        }
        val now = clock.instant()
        val packUnit = PackUnitEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            productVariantId = command.productVariantId,
            name = command.name.trim(),
            conversionQuantity = command.conversionQuantity,
            defaultPurchase = command.defaultPurchase,
            status = ACTIVE_STATUS,
            purchaseEnabled = purchaseEnabled,
            displayOrder = command.displayOrder ?: command.conversionQuantity,
            active = true,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            unitCode = unitCode,
        )
        jpaInsertRepository.insert(packUnit)
        audit(command.actor, BusinessAuditAction.PACK_UNIT_CREATED, "pack_unit", packUnit.id, after=snapshot(packUnit))
        return catalogEntityMapper.toDto(packUnit)
    }

    @Transactional
    fun updateVariant(command: UpdateProductVariantCommandDto): ProductVariantDto {
        productManagementAuthorization.requireManage(command.actor)
        catalogMutationLock.acquire(command.actor.tenantId)
        val variant = productVariantRepository.findForUpdate(
            command.actor.tenantId,
            command.productVariantId,
        )?.takeIf { it.productId == command.productId }
            ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        requireVersion(variant.updatedAt.toEpochMilli(), command.versionToken)
        requireDisplayOrder(command.displayOrder)
        val auditBefore = snapshot(variant)
        variant.variantName = command.variantName?.trim()?.takeIf(String::isNotBlank) ?: command.displayName.trim()
        variant.displayName = command.displayName.trim()
        variant.specificationText = command.specificationText?.trim()?.takeIf(String::isNotBlank)
        variant.barcode = command.barcode?.trim()?.takeIf(String::isNotBlank)
        requireCanonicalBaseUnit(getProductEntity(command.actor.tenantId, command.productId),command.baseUnit)
        variant.salesIncrementQuantity = command.salesIncrementQuantity
        command.sizeOption?.let { variant.sizeOption = it.trim().takeIf(String::isNotBlank) }
        command.displayOrder?.let { variant.displayOrder = it }
        if (variant.status != command.status) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        variant.updatedByUserId = command.actor.userId
        variant.updatedAt = clock.instant()
        audit(
            command.actor,
            BusinessAuditAction.VARIANT_UPDATED,
            "product_variant",
            variant.id,
            mapOf("change_reason" to command.changeReason.trim()),
            before=auditBefore,after=snapshot(variant),
        )
        productVariantRepository.flush()
        return catalogEntityMapper.toDto(variant)
    }

    @Transactional
    fun updatePackUnit(command: UpdatePackUnitCommandDto): PackUnitDto {
        productManagementAuthorization.requireManage(command.actor)
        val variant = productVariantRepository.findForUpdate(
            command.actor.tenantId,
            command.productVariantId,
        )?.takeIf { it.productId == command.productId }
            ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        val packUnit = packUnitRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.packUnitId,
        )?.takeIf { it.productVariantId == variant.id }
            ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
        requireVersion(packUnit.updatedAt.toEpochMilli(), command.versionToken)
        requireDisplayOrder(command.displayOrder)
        val purchaseEnabled = command.purchaseEnabled ?: packUnit.purchaseEnabled
        if (command.defaultPurchase && !purchaseEnabled) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val unitCode = command.unitCode?.let(::normalizedPackCode) ?: packUnit.unitCode
        if (!unitCode.equals(packUnit.unitCode, ignoreCase = true)) {
            requireUniquePackCode(command.actor.tenantId, variant.id, unitCode, packUnit.id)
        }
        val auditBefore = snapshot(packUnit)
        val now = clock.instant()
        if (packUnit.conversionQuantity != command.conversionQuantity) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        if (packUnit.status != command.status && command.status == INACTIVE_STATUS && variant.status == ACTIVE_STATUS) {
            val hasOtherBasePack = packUnitRepository
                .findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
                    command.actor.tenantId,
                    variant.id,
                )
                .any {
                    it.id != packUnit.id &&
                        it.status == ACTIVE_STATUS &&
                        it.conversionQuantity == 1
                }
            if (packUnit.conversionQuantity == 1 && !hasOtherBasePack) {
                throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            }
        }
        if (command.defaultPurchase) {
            packUnitRepository.findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
                command.actor.tenantId,
                variant.id,
            ).filter { it.id != packUnit.id && it.defaultPurchase && it.status == ACTIVE_STATUS }
                .forEach {
                    it.defaultPurchase = false
                    it.updatedAt = now
                }
        }
        packUnit.name = command.name.trim()
        packUnit.conversionQuantity = command.conversionQuantity
        packUnit.defaultPurchase = command.defaultPurchase
        packUnit.unitCode = unitCode
        packUnit.purchaseEnabled = purchaseEnabled
        command.displayOrder?.let { packUnit.displayOrder = it }
        packUnit.status = command.status
        packUnit.active = command.status == ACTIVE_STATUS
        packUnit.updatedByUserId = command.actor.userId
        packUnit.updatedAt = now
        audit(
            command.actor,
            BusinessAuditAction.PACK_UNIT_UPDATED,
            "pack_unit",
            packUnit.id,
            mapOf("change_reason" to command.changeReason.trim()),
            before=auditBefore,after=snapshot(packUnit),
        )
        packUnitRepository.flush()
        return catalogEntityMapper.toDto(packUnit)
    }

    @Transactional(readOnly = true)
    fun listPrices(actor: ActorDto, productId: UUID): List<ProductPriceDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        getProductEntity(actor.tenantId, productId)
        val includeManagement = productManagementAuthorization.canManage(actor)
        return productPriceRepository
            .findAllByTenantIdAndProductIdOrderByEffectiveFromDesc(actor.tenantId, productId)
            .flatMap(::allPriceDtos)
            .map { if (includeManagement) it else it.copy(changeReason = null) }
    }

    @Transactional
    fun changePrice(command: CreateProductPriceCommandDto): ProductPriceDto {
        return insertPrice(command)
    }

    @Transactional
    fun createPricePeriod(command: CreateProductPricePeriodCommandDto): List<ProductPriceDto> {
        val price = insertCanonicalPricePeriod(
            actor = command.actor,
            productId = command.productId,
            dispatchUnitPrice = command.dispatchUnitPrice,
            defaultAccountSalePrice = command.defaultSaleUnitPrice,
            recommendedRetailPrice = command.recommendedRetailUnitPrice,
            effectiveFrom = command.effectiveFrom,
            effectiveTo = command.effectiveTo,
            changeReason = command.changeReason,
        )
        return allPriceDtos(price)
    }

    @Transactional
    fun schedulePrice(command: CreateProductPriceCommandDto): ProductPriceDto {
        if (!command.effectiveFrom.isAfter(today(command.actor.tenantId))) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        return insertPrice(command)
    }

    private fun insertPrice(command: CreateProductPriceCommandDto): ProductPriceDto {
        productManagementAuthorization.requireManage(command.actor)
        requireWholeWonProposalPrice(command.unitPrice)
        lockProductPriceChanges(command.actor.tenantId, command.productId)
        if (command.effectiveTo?.isBefore(command.effectiveFrom) == true) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        productPriceRepository.findByTenantIdAndProductIdAndEffectiveFrom(
            command.actor.tenantId,
            command.productId,
            command.effectiveFrom,
        )?.let { exactPeriod ->
            requireUnreferencedPrice(exactPeriod)
            val before = priceAuditFields(exactPeriod, "before")
            val nextStart = activePrices(command.actor.tenantId, command.productId)
                .firstOrNull { it.effectiveFrom.isAfter(exactPeriod.effectiveFrom) }?.effectiveFrom
            if (command.effectiveTo != null && nextStart != null &&
                !command.effectiveTo.isBefore(nextStart)) {
                throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
            }
            when (command.priceType) {
                DISPATCH_PRICE_TYPE -> exactPeriod.dispatchUnitPrice = command.unitPrice
                RECOMMENDED_RETAIL_PRICE_TYPE -> exactPeriod.recommendedRetailPrice = command.unitPrice
                else -> exactPeriod.defaultAccountSalePrice = command.unitPrice
            }
            command.effectiveTo?.let { exactPeriod.effectiveTo = it }
            exactPeriod.changeReason = command.changeReason.trim()
            exactPeriod.updatedByUserId = command.actor.userId
            exactPeriod.updatedAt = clock.instant()
            productPriceRepository.flush()
            audit(
                command.actor,
                BusinessAuditAction.PRODUCT_PRICE_CREATED,
                "product_price",
                exactPeriod.id,
                before + priceAuditFields(exactPeriod, "after") + mapOf(
                    "operation" to "canonical_period_component_update",
                    "change_reason" to command.changeReason.trim(),
                ),
            )
            return toPriceDto(exactPeriod, command.priceType)
        }
        val baseline = productPriceRepository.findEffectivePrice(
            command.actor.tenantId,
            command.productId,
            command.effectiveFrom,
            command.priceType,
        )
        val price = insertCanonicalPricePeriod(
            actor = command.actor,
            productId = command.productId,
            dispatchUnitPrice = if (command.priceType == DISPATCH_PRICE_TYPE) {
                command.unitPrice
            } else {
                baseline?.dispatchUnitPrice ?: command.unitPrice
            },
            defaultAccountSalePrice = if (command.priceType == DEFAULT_SALE_PRICE_TYPE) {
                command.unitPrice
            } else {
                baseline?.defaultAccountSalePrice ?: command.unitPrice
            },
            recommendedRetailPrice = if (command.priceType == RECOMMENDED_RETAIL_PRICE_TYPE) {
                command.unitPrice
            } else {
                baseline?.recommendedRetailPrice
            },
            effectiveFrom = command.effectiveFrom,
            effectiveTo = command.effectiveTo,
            changeReason = command.changeReason,
        )
        return toPriceDto(price, command.priceType)
    }

    private fun insertCanonicalPricePeriod(
        actor: ActorDto,
        productId: UUID,
        dispatchUnitPrice: BigDecimal,
        defaultAccountSalePrice: BigDecimal,
        recommendedRetailPrice: BigDecimal?,
        effectiveFrom: LocalDate,
        effectiveTo: LocalDate?,
        changeReason: String,
    ): ProductPriceEntity {
        productManagementAuthorization.requireManage(actor)
        requireWholeWonProposalPrice(dispatchUnitPrice)
        requireWholeWonProposalPrice(defaultAccountSalePrice)
        requireWholeWonProposalPrice(recommendedRetailPrice)
        lockProductPriceChanges(actor.tenantId, productId)
        val existing = activePrices(actor.tenantId, productId)
        if (existing.any { it.effectiveFrom == effectiveFrom }) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
        }
        if (effectiveTo?.isBefore(effectiveFrom) == true) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val nextStart = existing.firstOrNull { it.effectiveFrom.isAfter(effectiveFrom) }
            ?.effectiveFrom
        if (nextStart != null && effectiveTo?.isAfter(nextStart.minusDays(1)) == true) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
        }
        val now = clock.instant()
        val price = ProductPriceEntity(
            id = UUID.randomUUID(),
            tenantId = actor.tenantId,
            productId = productId,
            dispatchUnitPrice = dispatchUnitPrice,
            defaultAccountSalePrice = defaultAccountSalePrice,
            recommendedRetailPrice = recommendedRetailPrice,
            effectiveFrom = effectiveFrom,
            effectiveTo = effectiveTo ?: nextStart?.minusDays(1),
            status = ACTIVE_STATUS,
            createdAt = now,
            createdBy = actor.userId,
            updatedByUserId = actor.userId,
            changeReason = changeReason.trim(),
            updatedAt = now,
        )
        val predecessor = existing.lastOrNull { it.effectiveFrom.isBefore(effectiveFrom) }
            ?.takeIf { it.effectiveTo == null || !it.effectiveTo!!.isBefore(effectiveFrom) }
        val predecessorBefore = predecessor?.let { priceAuditFields(it, "previous_before") }.orEmpty()
        try {
            predecessor?.let {
                requireMutablePeriodEnd(it, actor)
                it.effectiveTo = effectiveFrom.minusDays(1)
                it.updatedAt = now
                it.updatedByUserId = actor.userId
                productPriceRepository.saveAndFlush(it)
            }
            jpaInsertRepository.insertAndFlush(price)
        } catch (exception: DataIntegrityViolationException) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT, exception)
        }
        audit(
            actor,
            BusinessAuditAction.PRODUCT_PRICE_CREATED,
            "product_price",
            price.id,
            priceAuditFields(price, "after") + predecessorBefore +
                predecessor?.let { priceAuditFields(it, "previous_after") }.orEmpty() +
                mapOf("change_reason" to changeReason.trim()),
        )
        return price
    }

    @Transactional(readOnly = true)
    fun getCurrentPrice(
        actor: ActorDto,
        productId: UUID,
        priceType: String,
    ): ProductPriceDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        getProductEntity(actor.tenantId, productId)
        return productPriceRepository.findEffectivePrice(
            actor.tenantId,
            productId,
            today(actor.tenantId),
            priceType,
        )?.let { visiblePrice(toPriceDto(it, priceType), actor) }
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }

    @Transactional(readOnly = true)
    fun getPrice(actor: ActorDto, productId: UUID, priceId: UUID): ProductPriceDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        getProductEntity(actor.tenantId, productId)
        return productPriceRepository.findByTenantIdAndId(actor.tenantId, priceId)
            ?.takeIf { it.productId == productId }
            ?.let { visiblePrice(toPriceDto(it, DEFAULT_SALE_PRICE_TYPE), actor) }
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }

    @Transactional
    fun updateFuturePrice(
        actor: ActorDto,
        productId: UUID,
        priceId: UUID,
        unitPrice: BigDecimal,
        effectiveFrom: LocalDate,
        changeReason: String,
    ): ProductPriceDto {
        productManagementAuthorization.requireManage(actor)
        requireWholeWonProposalPrice(unitPrice)
        lockProductPriceChanges(actor.tenantId, productId)
        val price = productPriceRepository.findByTenantIdAndId(actor.tenantId, priceId)
            ?.takeIf { it.productId == productId }
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
        val today = today(actor.tenantId)
        if (!price.effectiveFrom.isAfter(today) || !effectiveFrom.isAfter(today)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        requireUnreferencedPrice(price)
        val peers = activePrices(actor.tenantId, productId)
            .filter { it.id != price.id }
        val previous = peers.lastOrNull { it.effectiveFrom.isBefore(price.effectiveFrom) }
        val next = peers.firstOrNull { it.effectiveFrom.isAfter(price.effectiveFrom) }
        if (previous?.effectiveFrom?.let { !effectiveFrom.isAfter(it) } == true ||
            next?.effectiveFrom?.let { !effectiveFrom.isBefore(it) } == true ||
            price.effectiveTo?.let { effectiveFrom.isAfter(it) } == true) {
            throw BusinessException(ErrorCode.PRICE_EFFECTIVE_PERIOD_CONFLICT)
        }
        val before = priceAuditFields(price, "before")
        val adjustPrevious = previous?.takeIf {
            it.effectiveTo == price.effectiveFrom.minusDays(1) ||
                it.effectiveTo?.let { end -> !end.isBefore(effectiveFrom) } == true
        }
        val previousBefore = adjustPrevious?.let { priceAuditFields(it, "previous_before") }.orEmpty()
        val changedPrevious = adjustPrevious?.takeIf { it.effectiveTo != effectiveFrom.minusDays(1) }
        changedPrevious?.let { requireMutablePeriodEnd(it, actor) }
        val movingEarlier = effectiveFrom.isBefore(price.effectiveFrom)
        val now = clock.instant()
        fun updatePreviousEnd() {
            changedPrevious?.let {
                it.effectiveTo = effectiveFrom.minusDays(1)
                it.updatedAt = now
                it.updatedByUserId = actor.userId
                productPriceRepository.flush()
            }
        }
        // Shrink before extending so the immediate PostgreSQL exclusion stays valid.
        if (movingEarlier) updatePreviousEnd()
        price.defaultAccountSalePrice = unitPrice
        price.effectiveFrom = effectiveFrom
        price.changeReason = changeReason.trim()
        price.updatedByUserId = actor.userId
        price.updatedAt = now
        productPriceRepository.flush()
        if (!movingEarlier) updatePreviousEnd()
        audit(
            actor,
            BusinessAuditAction.PRODUCT_PRICE_CREATED,
            "product_price",
            price.id,
            before + priceAuditFields(price, "after") + previousBefore +
                adjustPrevious?.let { priceAuditFields(it, "previous_after") }.orEmpty() +
                mapOf("change_reason" to changeReason.trim(), "operation" to "future_update"),
        )
        return toPriceDto(price, DEFAULT_SALE_PRICE_TYPE)
    }

    private fun toDetailedDto(product: ProductEntity, actor: ActorDto): ProductDto {
        val admin = productManagementAuthorization.canManage(actor)
        val creatorVisible = admin || AuthorizationService.SALES_REP_ROLE in actor.roles
        val authors = if (creatorVisible) appUserRepository.findAllByTenantIdAndIdIn(
            product.tenantId, listOf(product.createdByUserId, product.updatedByUserId).distinct(),
        ).associate { it.id to it.displayName } else emptyMap()
        val variants = productVariantRepository
            .findAllByTenantIdAndProductIdOrderByDisplayName(product.tenantId, product.id)
        val packUnitsByVariantId = loadPackUnitsByVariantId(product.tenantId, variants)
        val currentPrice = productPriceRepository.findEffectivePrice(
            product.tenantId, product.id, today(product.tenantId), DEFAULT_SALE_PRICE_TYPE,
        )
        return catalogEntityMapper.toDto(product).copy(
            createdByUserId = product.createdByUserId.takeIf { creatorVisible },
            updatedByUserId = product.updatedByUserId.takeIf { admin },
            createdByUserName = authors[product.createdByUserId],
            updatedByUserName = authors[product.updatedByUserId].takeIf { admin },
            defaultSalePrice = currentPrice?.defaultAccountSalePrice ?: BigDecimal.ZERO,
            dispatchUnitPrice = currentPrice?.dispatchUnitPrice,
            recommendedRetailPrice = currentPrice?.recommendedRetailPrice,
            hasCurrentDefaultSalePrice = currentPrice != null,
            activationReady = isActivationReady(product, variants, packUnitsByVariantId, currentPrice != null),
            categoryName = productCategoryRepository
                .findByTenantIdAndId(product.tenantId, product.categoryId)?.name,
            variants = variants.sortedWith(compareBy<ProductVariantEntity> { it.displayOrder }.thenBy { it.id }).map { variant ->
                catalogEntityMapper.toDto(variant).copy(
                    packUnits = packUnitsByVariantId[variant.id]
                        .orEmpty()
                        .map(catalogEntityMapper::toDto),
                )
            },
        )
    }

    private fun isActivationReady(
        product: ProductEntity,
        variants: List<ProductVariantEntity>,
        packs: Map<UUID, List<PackUnitEntity>>,
        hasCurrentPrice: Boolean,
    ): Boolean {
        val activeVariants = variants.filter { it.active }
        return product.name.isNotBlank() && product.baseUnitCode.isNotBlank() && hasCurrentPrice &&
            activeVariants.isNotEmpty() && activeVariants.all { variant ->
                packs[variant.id].orEmpty().any { it.active && it.conversionQuantity == 1 }
            }
    }

    private fun loadPackUnitsByVariantId(
        tenantId: UUID,
        variants: List<ProductVariantEntity>,
    ): Map<UUID, List<PackUnitEntity>> = variants
        .map(ProductVariantEntity::id)
        .chunked(DETAIL_BATCH_SIZE)
        .flatMap { variantIds ->
            packUnitRepository
                .findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
                    tenantId,
                    variantIds,
                )
        }
        .sortedWith(compareBy<PackUnitEntity> { it.displayOrder }.thenBy { it.id })
        .groupBy(PackUnitEntity::productVariantId)

    private fun categoryNames(tenantId: UUID, categoryIds: Collection<UUID>): Map<UUID, String> =
        if (categoryIds.isEmpty()) emptyMap() else productCategoryRepository
            .findAllByTenantIdAndIdIn(tenantId, categoryIds.distinct())
            .associate { it.id to it.name }

    private fun requireActiveCategory(tenantId: UUID, categoryId: UUID): String =
        productCategoryRepository.findByTenantIdAndId(tenantId, categoryId)
            ?.takeIf { it.active }
            ?.name
            ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)

    private fun getProductEntity(tenantId: UUID, productId: UUID): ProductEntity =
        productRepository.findByTenantIdAndId(tenantId, productId)
            ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)

    private fun lockProductPriceChanges(tenantId: UUID, productId: UUID) {
        productRepository.findForPriceChange(tenantId, productId)
            ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
    }

    private fun requireUnreferencedPrice(price: ProductPriceEntity) {
        if (productPriceRepository.hasReferences(price.tenantId, price.id)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun requireMutablePeriodEnd(price: ProductPriceEntity, actor: ActorDto) {
        if (price.effectiveTo?.isBefore(today(actor.tenantId)) == true) {
            requireUnreferencedPrice(price)
        }
    }

    private fun visiblePrice(price: ProductPriceDto, actor: ActorDto): ProductPriceDto =
        if (productManagementAuthorization.canManage(actor)) price else price.copy(changeReason = null)

    private fun priceAuditFields(price: ProductPriceEntity, prefix: String): Map<String, String> = mapOf(
        "${prefix}_product_price_id" to price.id.toString(),
        "${prefix}_dispatch_unit_price" to price.dispatchUnitPrice.toPlainString(),
        "${prefix}_default_account_sale_price" to price.defaultAccountSalePrice.toPlainString(),
        "${prefix}_recommended_retail_price" to (price.recommendedRetailPrice?.toPlainString() ?: "null"),
        "${prefix}_effective_from" to price.effectiveFrom.toString(),
        "${prefix}_effective_to" to (price.effectiveTo?.toString() ?: "null"),
    )

    private fun validateFamily(tenantId: UUID, familyId: UUID?, displayOrder: Int?) {
        if ((familyId == null) != (displayOrder == null)) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (displayOrder != null && displayOrder < 0) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        familyId?.let {
            productFamilyRepository.findByTenantIdAndId(tenantId, it)
                ?.takeIf(ProductFamilyEntity::active)
                ?: throw BusinessException(ErrorCode.PRODUCT_FAMILY_INACTIVE)
        }
    }

    private fun getVariantEntity(
        tenantId: UUID,
        productId: UUID,
        variantId: UUID,
    ): ProductVariantEntity = productVariantRepository.findByTenantIdAndId(tenantId, variantId)
        ?.takeIf { it.productId == productId }
        ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)

    private fun getPackUnitEntity(
        tenantId: UUID,
        variantId: UUID,
        packUnitId: UUID,
    ): PackUnitEntity = packUnitRepository.findByTenantIdAndId(tenantId, packUnitId)
        ?.takeIf { it.productVariantId == variantId }
        ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)

    private fun activePrices(
        tenantId: UUID,
        productId: UUID,
    ): List<ProductPriceEntity> = productPriceRepository
        .findAllByTenantIdAndProductIdOrderByEffectiveFromDesc(tenantId, productId)
        .sortedBy(ProductPriceEntity::effectiveFrom)

    private fun allPriceDtos(price: ProductPriceEntity): List<ProductPriceDto> = buildList {
        add(toPriceDto(price, DEFAULT_SALE_PRICE_TYPE))
        add(toPriceDto(price, DISPATCH_PRICE_TYPE))
        if (price.recommendedRetailPrice != null) {
            add(toPriceDto(price, RECOMMENDED_RETAIL_PRICE_TYPE))
        }
    }

    private fun toPriceDto(price: ProductPriceEntity, priceType: String): ProductPriceDto = ProductPriceDto(
        id = price.id,
        productId = price.productId,
        unitPrice = when (priceType) {
            DISPATCH_PRICE_TYPE -> price.dispatchUnitPrice
            RECOMMENDED_RETAIL_PRICE_TYPE -> price.recommendedRetailPrice
                ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
            else -> price.defaultAccountSalePrice
        },
        priceType = priceType,
        effectiveFrom = price.effectiveFrom,
        effectiveTo = price.effectiveTo,
        status = price.status,
        createdAt = price.createdAt,
        createdBy = price.createdBy,
        changeReason = price.changeReason,
        updatedAt = price.updatedAt,
    )

    private fun requireDisplayOrder(displayOrder: Int?) {
        if (displayOrder != null && displayOrder < 0) throw BusinessException(ErrorCode.VALIDATION_FAILED)
    }

    private fun normalizedPackCode(value: String): String = value.trim().uppercase().also {
        if (it.isBlank() || it.length > 20) throw BusinessException(ErrorCode.VALIDATION_FAILED)
    }

    private fun requireUniquePackCode(tenantId: UUID, variantId: UUID, code: String, excluding: UUID? = null) {
        if (packUnitRepository.findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(tenantId, variantId)
            .any { it.id != excluding && it.unitCode.equals(code, ignoreCase = true) }) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
    }

    private fun packUnitCode(name: String, conversionQuantity: Int, baseUnit: String): String {
        if (conversionQuantity == 1) return baseUnit.trim().uppercase()
        val normalizedName = name.trim()
        return when {
            normalizedName.contains("박스", ignoreCase = true) ||
                normalizedName.contains("box", ignoreCase = true) -> "BOX"
            normalizedName.contains("카툰", ignoreCase = true) ||
                normalizedName.contains("carton", ignoreCase = true) -> "CT"
            else -> normalizedName.uppercase()
        }
    }

    private fun today(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun requireCanonicalBaseUnit(product: ProductEntity, requested: String) {
        if (!product.baseUnitCode.equals(requested.trim(), ignoreCase = true)) {
            throw BusinessException(ErrorCode.PRODUCT_BASE_UNIT_IMMUTABLE)
        }
    }

    private fun requireVersion(current: Long, requested: Long) {
        if (current != requested) throw BusinessException(ErrorCode.CONFLICT)
    }

    private fun audit(
        actor: ActorDto,
        action: BusinessAuditAction,
        entityType: String,
        entityId: UUID,
        metadata: Map<String, String> = emptyMap(),
        before: CatalogAuditSnapshotDto? = null,
        after: CatalogAuditSnapshotDto? = null,
        idempotencyKey: String? = null,
        payloadHash: String? = null,
    ) {
        val command = SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = entityType,
                entityId = entityId,
                metadata = metadata,
                idempotencyKey = idempotencyKey,
                payloadHash = payloadHash,
            )
        if (before != null || after != null) securityAuditService.recordCatalog(command,before,after)
        else securityAuditService.record(command)
    }

    private fun snapshot(product: ProductEntity) = CatalogAuditSnapshotDto(
        code=product.code,name=product.name,nameAbbr=product.productNameAbbr,active=product.active,
        category=product.category,productFamilyId=product.productFamilyId,familyDisplayOrder=product.familyDisplayOrder,
        baseUnitCode=product.baseUnitCode,memoPresent=!product.memo.isNullOrBlank(),
    )
    private fun snapshot(variant: ProductVariantEntity) = CatalogAuditSnapshotDto(
        variantCode=variant.variantCode,variantName=variant.variantName,active=variant.active,baseUnitCode=variant.baseUnit,
        sizeOption=variant.sizeOption,displayOrder=variant.displayOrder,
    )
    private fun snapshot(pack: PackUnitEntity) = CatalogAuditSnapshotDto(
        packUnitCode=pack.unitCode,packUnitName=pack.name,baseQuantity=pack.conversionQuantity,
        defaultPurchaseUnit=pack.defaultPurchase,active=pack.active,
        purchaseEnabled=pack.purchaseEnabled,displayOrder=pack.displayOrder,
    )

    private companion object {
        const val ACTIVE_STATUS = "active"
        const val INACTIVE_STATUS = "inactive"
        const val DEFAULT_SALE_PRICE_TYPE = "default_sale"
        const val DISPATCH_PRICE_TYPE = "dispatch"
        const val RECOMMENDED_RETAIL_PRICE_TYPE = "recommended_retail"
        const val DEFAULT_TAX_TYPE = "taxable"
        const val DETAIL_BATCH_SIZE = 100
    }
}
