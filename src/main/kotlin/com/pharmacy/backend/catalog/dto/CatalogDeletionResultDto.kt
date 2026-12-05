package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class CatalogDeletionResultDto(
    val targetType: String,
    val productId: UUID,
    val productVariantId: UUID?,
    val deleted: Boolean,
)
