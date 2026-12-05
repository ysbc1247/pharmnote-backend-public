package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.catalog.entity.ProductEntity
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductCategoryRepository
import com.pharmacy.backend.catalog.repository.ProductFamilyRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.repository.StockBalanceRepository
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestCatalogProductDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestCatalogSupplierDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestPackUnitDto
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PurchaseRequestCatalogService(
    private val supplierRepository: SupplierRepository,
    private val supplierProductMappingRepository: SupplierProductMappingRepository,
    private val supplierProductPriceRepository: SupplierProductPriceRepository,
    private val productRepository: ProductRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val packUnitRepository: PackUnitRepository,
    private val productCategoryRepository: ProductCategoryRepository,
    private val productFamilyRepository: ProductFamilyRepository,
    private val stockBalanceRepository: StockBalanceRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun listSuppliers(actor: ActorDto): List<PurchaseRequestCatalogSupplierDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        return supplierRepository
            .findAllByTenantIdAndActiveTrueAndStatusOrderByNameAsc(actor.tenantId, ACTIVE)
            .map { supplier ->
                PurchaseRequestCatalogSupplierDto(
                    supplierId = supplier.id,
                    supplierCode = supplier.code,
                    supplierName = supplier.name,
                    supplierRequestEnabled = supplier.supplierRequestEnabled,
                    directPurchaseEnabled = supplier.directPurchaseEnabled,
                )
            }
    }

    @Transactional(readOnly = true)
    fun listProducts(
        actor: ActorDto,
        supplierId: UUID,
        search: String?,
    ): List<PurchaseRequestCatalogProductDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        supplierRepository.findByTenantIdAndId(actor.tenantId, supplierId)
            ?.takeIf { it.active && it.status == ACTIVE }
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)

        val mappings = supplierProductMappingRepository
            .findAllByTenantIdAndSupplierIdOrderByCreatedAtDesc(actor.tenantId, supplierId)
            .filter { it.active && it.status == ACTIVE }
        if (mappings.isEmpty()) return emptyList()

        val products = productRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            mappings.map { it.productId },
        ).filter { it.status == ACTIVE }
        val productsById = products.associateBy(ProductEntity::id)
        val variants = productVariantRepository
            .findAllByTenantIdAndProductIdInOrderByProductIdAscDisplayNameAsc(
                actor.tenantId,
                products.map { it.id },
            )
            .filter { it.status == ACTIVE }
        val packsByVariant = packUnitRepository
            .findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
                actor.tenantId,
                variants.map { it.id },
            )
            .filter { it.status == ACTIVE && it.purchaseEnabled }
            .sortedWith(compareBy<com.pharmacy.backend.catalog.entity.PackUnitEntity> { it.displayOrder }.thenBy { it.id })
            .groupBy { it.productVariantId }
        val familyIds = products.mapNotNull { it.productFamilyId }.distinct()
        val familiesById = if (familyIds.isEmpty()) emptyMap() else {
            productFamilyRepository.findAllByTenantIdAndIdIn(actor.tenantId, familyIds)
                .filter { it.active }
                .associateBy { it.id }
        }
        val categoryIds = (
            products.map { it.categoryId } +
                familiesById.values.mapNotNull { it.categoryId }
            ).distinct()
        val categoryNamesById = if (categoryIds.isEmpty()) emptyMap() else {
            productCategoryRepository.findAllByTenantIdAndIdIn(actor.tenantId, categoryIds)
                .associate { it.id to it.name }
        }
        val vehicleLocation = stockLocationRepository
            .findByTenantIdAndOwnerUserIdAndLocationTypeAndStatus(
                actor.tenantId,
                actor.userId,
                InventoryService.VEHICLE_LOCATION,
                ACTIVE,
            )
        val vehicleStockByVariant = vehicleLocation?.let { location ->
            stockBalanceRepository
                .findAllByTenantIdAndStockLocationIdAndProductVariantIdIn(
                    actor.tenantId,
                    location.id,
                    variants.map { it.id },
                )
                .associate { it.productVariantId to it.quantity }
        }.orEmpty()
        val mappingsByProduct = mappings.associateBy { it.productId }
        val today = businessDate(actor.tenantId)
        val normalizedSearch = search?.trim()?.lowercase().orEmpty()

        return variants.mapNotNull { variant ->
            val product = productsById[variant.productId] ?: return@mapNotNull null
            val mapping = mappingsByProduct[product.id] ?: return@mapNotNull null
            val price = supplierProductPriceRepository.findEffectivePrice(
                actor.tenantId,
                mapping.id,
                today,
            )
            val family = product.productFamilyId?.let(familiesById::get)
            val searchable = listOfNotNull(
                product.code,
                product.name,
                product.productNameAbbr,
                mapping.supplierProductCode,
                mapping.supplierProductName,
                family?.name,
                variant.displayName,
                variant.variantName,
                variant.sku,
                variant.specificationText,
            ).joinToString(" ").lowercase()
            if (normalizedSearch.isNotEmpty() && normalizedSearch !in searchable) {
                return@mapNotNull null
            }
            val packs = packsByVariant[variant.id].orEmpty()
            if (packs.isEmpty()) return@mapNotNull null
            PurchaseRequestCatalogProductDto(
                supplierProductId = mapping.id,
                supplierId = mapping.supplierId,
                productId = product.id,
                productCode = product.code,
                productName = product.name,
                productNameAbbr = product.productNameAbbr,
                categoryName = categoryNamesById[family?.categoryId ?: product.categoryId],
                productFamilyId = family?.id,
                productFamilyName = family?.name,
                productVariantId = variant.id,
                productVariantName = variant.displayName,
                specificationText = variant.specificationText,
                baseUnit = variant.baseUnit,
                vehicleStockQuantity = vehicleStockByVariant[variant.id] ?: 0,
                supplierProductPriceId = price?.id,
                purchaseBaseUnitPrice = price?.purchaseBaseUnitPrice,
                priceEffectiveFrom = price?.effectiveFrom,
                packUnits = packs.map { pack ->
                    PurchaseRequestPackUnitDto(
                        packUnitId = pack.id,
                        name = pack.name,
                        unitCode = pack.unitCode,
                        conversionQuantity = pack.conversionQuantity,
                        defaultPurchase = pack.defaultPurchase,
                    )
                },
            )
        }.sortedWith(
            compareBy<PurchaseRequestCatalogProductDto>(
                { it.productFamilyName ?: it.productName },
                { it.productName },
                { it.productVariantName },
            ),
        )
    }

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private companion object {
        const val ACTIVE = "active"
    }
}
