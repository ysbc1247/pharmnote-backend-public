package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class CatalogDeletionTargetDto(
    val targetType: String,
    val productId: UUID,
    val productVariantId: UUID?,
    val name: String,
    val code: String?,
    val allowed: Boolean,
    val blockers: List<CatalogDeletionBlockerDto>,
    val dependencies: CatalogDeletionDependenciesDto,
    val previewVersion: String,
)
