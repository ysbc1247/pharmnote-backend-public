package com.pharmacy.backend.courier.service

import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.catalog.entity.ProductPriceEntity
import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity
import com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class CourierCompletionPricing(
    val variants: Map<UUID, ProductVariantEntity>,
    val dispatch: Map<UUID, ProductPriceEntity>,
    val purchase: Map<UUID, SupplierProductPriceEntity>,
    val adjustedPurchase: Map<UUID, BigDecimal>,
)

@Service
class CourierCompletionPricingService(
    private val variants: ProductVariantRepository,
    private val prices: ProductPriceRepository,
    private val supplierPrices: SupplierProductPriceRepository,
    private val audits: AuditEventRepository,
) {
    @Transactional(readOnly = true)
    fun load(tenantId: UUID, details: List<CourierRequestDetailEntity>, date: LocalDate): CourierCompletionPricing {
        val variantIds = details.map { it.productVariantId }.distinct()
        val variantMap = variantIds.chunked(100).flatMap { variants.findAllByTenantIdAndIdIn(tenantId, it) }.associateBy { it.id }
        val productIds = variantMap.values.map { it.productId }.distinct()
        val dispatch = productIds.chunked(100).flatMap { prices.findAllEffectivePrices(tenantId, it, date, "dispatch") }
            .groupBy { it.productId }.mapValues { (_, rows) -> rows.maxWith(compareBy<ProductPriceEntity> { it.effectiveFrom }.thenBy { it.id }) }
        if (variantMap.keys != variantIds.toSet() || dispatch.keys != productIds.toSet()) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val purchase = details.mapNotNull { it.supplierProductMappingId }.distinct().chunked(100)
            .flatMap { supplierPrices.findAllByTenantIdAndSupplierProductMappingIdInOrderBySupplierProductMappingIdAscEffectiveFromDesc(tenantId, it) }
            .filter { it.status == "active" && !it.effectiveFrom.isAfter(date) && (it.effectiveTo == null || date.isBefore(it.effectiveTo)) }
            .groupBy { it.supplierProductMappingId }.mapValues { (_, rows) -> rows.first() }
        val adjustments = details.map { it.id }.chunked(100).flatMap {
            audits.findAllByTenantIdAndActionAndEntityTypeAndEntityIdInOrderByOccurredAtDesc(tenantId,
                "courier_request.purchase_price_adjusted", "courier_request_detail", it)
        }.groupBy { it.entityId }.mapValues { (_, rows) -> rows.first().metadata.getValue("adjustedPurchaseBaseUnitPrice").toBigDecimal() }
        return CourierCompletionPricing(variantMap, dispatch, purchase, adjustments)
    }
}
