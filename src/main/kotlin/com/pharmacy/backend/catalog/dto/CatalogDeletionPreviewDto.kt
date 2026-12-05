package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class CatalogDeletionPreviewDto(
    val product: CatalogDeletionTargetDto?,
    val variants: List<CatalogDeletionTargetDto>,
)
