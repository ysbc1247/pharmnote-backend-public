package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductActivationPreviewDto
import java.util.UUID

data class ProductActivationPreviewResponse(
    val productId: UUID,
    val requestedStatus: String,
    val activeVariantCount: Int,
    val variantIdsMissingBasePackUnit: List<UUID>,
    val hasCurrentDefaultSalePrice: Boolean,
    val canChange: Boolean,
    val blockers: List<String>,
) {
    companion object {
        fun from(dto: ProductActivationPreviewDto) = ProductActivationPreviewResponse(
            productId = dto.productId,
            requestedStatus = dto.requestedStatus,
            activeVariantCount = dto.activeVariantCount,
            variantIdsMissingBasePackUnit = dto.variantIdsMissingBasePackUnit,
            hasCurrentDefaultSalePrice = dto.hasCurrentDefaultSalePrice,
            canChange = dto.canChange,
            blockers = dto.blockers,
        )
    }
}
