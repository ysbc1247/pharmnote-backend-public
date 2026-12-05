package com.pharmacy.backend.courier.service

import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity

internal object CourierPriceProvenance {
    private val sourceTypes = setOf("recent_actual_sale", "account_product_mapping", "product_price")

    fun requiresRefresh(line: CourierRequestDetailEntity): Boolean =
        line.recommendedPriceReferenceDate == null || line.recommendedPriceSourceId == null ||
            line.recommendedPriceSourceType !in sourceTypes ||
            (line.saleUnitPriceSnapshot.compareTo(line.recommendedSalePrice) != 0 &&
                (line.priceChangeReason.isNullOrBlank() || line.priceOverriddenByUserId == null || line.priceOverriddenAt == null))
}
