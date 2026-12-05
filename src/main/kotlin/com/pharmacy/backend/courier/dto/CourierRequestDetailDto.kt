package com.pharmacy.backend.courier.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CourierRequestDetailDto(
    val id: UUID,
    val courierRequestId: UUID,
    val productVariantId: UUID,
    val productCode: String? = null,
    val productName: String? = null,
    val variantName: String? = null,
    val supplierProductMappingId: UUID?,
    val supplierProductCode: String? = null,
    val requestedQuantity: Int,
    val shippedQuantity: Int,
    val shortageQuantity: Int,
    val saleUnitPriceSnapshot: BigDecimal,
    val recommendedSalePrice: BigDecimal,
    val recommendedPriceSourceType: String,
    val recommendedPriceSourceId: UUID?,
    val priceChangeReason: String?,
    val recommendedPriceReferenceDate: java.time.LocalDate? = null,
    val priceOverriddenByUserId: UUID? = null,
    val priceOverriddenAt: Instant? = null,
    val priceProvenanceRefreshRequired: Boolean = false,
    val purchaseUnitPriceSnapshot: BigDecimal?,
    val requestedPurchaseUnitPrice: BigDecimal? = null,
    val currentPurchaseUnitPrice: BigDecimal? = null,
    val purchasePriceAdjustmentReason: String? = null,
    val purchasePriceAdjustedAt: Instant? = null,
    val requestLineMemo: String? = null,
    val supplierLineMemo: String? = null,
    val status: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val sourceOrderRequestId: UUID? = null,
)
