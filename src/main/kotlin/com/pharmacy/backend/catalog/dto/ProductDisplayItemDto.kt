package com.pharmacy.backend.catalog.dto

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class ProductDisplayChildDto(
    val productId: UUID,
    val productCode: String?,
    val productName: String,
    val productNameAbbr: String?,
    val productVariantId: UUID,
    val variantCode: String?,
    val variantName: String,
    val recommendedPrice: BigDecimal?,
    val priceSource: String?,
    val priceEffectiveFrom: LocalDate?,
    val salesIncrementQuantity: Int,
    val sellable: Boolean,
)

data class ProductDisplayItemDto(
    val displayItemType: String,
    val productFamilyId: UUID?,
    val productId: UUID?,
    val displayName: String,
    val categoryName: String?,
    val priceDisplayMode: String,
    val childMatchHint: String?,
    val children: List<ProductDisplayChildDto>,
)
