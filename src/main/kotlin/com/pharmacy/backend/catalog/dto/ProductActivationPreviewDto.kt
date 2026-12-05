package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class ProductActivationPreviewDto(
    val productId: UUID,
    val requestedStatus: String,
    val activeVariantCount: Int,
    val variantIdsMissingBasePackUnit: List<UUID>,
    val hasCurrentDefaultSalePrice: Boolean,
    val canChange: Boolean,
    val blockers: List<String>,
)
