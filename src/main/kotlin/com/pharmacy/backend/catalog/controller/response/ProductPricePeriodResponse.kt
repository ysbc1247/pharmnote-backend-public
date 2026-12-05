package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductPriceDto
import java.time.LocalDate

data class ProductPricePeriodResponse(
    val effectiveFrom: LocalDate,
    val effectiveTo: LocalDate?,
    val defaultSale: ProductPriceResponse,
    val dispatch: ProductPriceResponse,
    val recommendedRetail: ProductPriceResponse,
) {
    companion object {
        fun from(prices: List<ProductPriceDto>): ProductPricePeriodResponse {
            val byType = prices.associateBy(ProductPriceDto::priceType)
            val defaultSale = requireNotNull(byType["default_sale"])
            val dispatch = requireNotNull(byType["dispatch"])
            val recommendedRetail = requireNotNull(byType["recommended_retail"])
            return ProductPricePeriodResponse(
                effectiveFrom = defaultSale.effectiveFrom,
                effectiveTo = defaultSale.effectiveTo,
                defaultSale = ProductPriceResponse.from(defaultSale),
                dispatch = ProductPriceResponse.from(dispatch),
                recommendedRetail = ProductPriceResponse.from(recommendedRetail),
            )
        }
    }
}
