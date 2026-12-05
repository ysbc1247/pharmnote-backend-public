package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductDisplayItemDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class ProductDisplayChildResponse(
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

data class ProductDisplayItemResponse(
    val displayItemType: String,
    val productFamilyId: UUID?,
    val productId: UUID?,
    val displayName: String,
    val categoryName: String?,
    val priceDisplayMode: String,
    val childMatchHint: String?,
    val childProducts: List<ProductDisplayChildResponse>,
) {
    companion object {
        fun from(dto: ProductDisplayItemDto) = ProductDisplayItemResponse(
            dto.displayItemType,
            dto.productFamilyId,
            dto.productId,
            dto.displayName,
            dto.categoryName,
            dto.priceDisplayMode,
            dto.childMatchHint,
            dto.children.map {
                ProductDisplayChildResponse(
                    it.productId, it.productCode, it.productName, it.productNameAbbr, it.productVariantId,
                    it.variantCode, it.variantName, it.recommendedPrice, it.priceSource,
                    it.priceEffectiveFrom, it.salesIncrementQuantity, it.sellable,
                )
            },
        )
    }
}
