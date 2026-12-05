package com.pharmacy.backend.courier.service

import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.courier.dto.CourierCatalogProductDto
import com.pharmacy.backend.courier.mapper.CourierCatalogMapper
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
class CourierCatalogService(
    private val suppliers: SupplierRepository,
    private val mappings: SupplierProductMappingRepository,
    private val prices: SupplierProductPriceRepository,
    private val products: ProductRepository,
    private val authorization: AuthorizationService,
    private val tenants: TenantService,
    private val mapper: CourierCatalogMapper,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun listProducts(actor: ActorDto, supplierId: UUID): List<CourierCatalogProductDto> {
        authorization.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        suppliers.findByTenantIdAndId(actor.tenantId, supplierId)
            ?.takeIf { it.active && it.courierDirectEnabled }
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        val eligible = mappings.findAllByTenantIdAndSupplierIdOrderByCreatedAtDesc(actor.tenantId, supplierId)
            .filter { it.active && it.courierDirectEnabled }
        if (eligible.isEmpty()) return emptyList()
        val activeProductIds = eligible.map { it.productId }.distinct().chunked(100)
            .flatMap { products.findAllByTenantIdAndIdIn(actor.tenantId, it) }
            .filter { it.status == "active" }.map { it.id }.toSet()
        val visible = eligible.filter { it.productId in activeProductIds }
        val date = LocalDate.now(clock.withZone(ZoneId.of(tenants.getActiveTenant(actor.tenantId).timezone)))
        val currentPrices = visible.map { it.id }.chunked(100)
            .flatMap { prices.findAllEffectivePricesOnBusinessDate(actor.tenantId, it, date) }
            .sortedWith(compareByDescending<com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity> { it.effectiveFrom }.thenBy { it.id })
            .distinctBy { it.supplierProductMappingId }.associateBy { it.supplierProductMappingId }
        return visible.sortedBy { it.id }.map { mapper.toDto(it, currentPrices[it.id], date) }
    }
}
