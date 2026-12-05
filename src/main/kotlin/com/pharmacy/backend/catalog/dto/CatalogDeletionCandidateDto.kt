package com.pharmacy.backend.catalog.dto

import java.util.UUID

/** Bounded repository projection; reference evidence never includes customer payloads. */
data class CatalogDeletionCandidateDto(
    val targetType: String,
    val productId: UUID,
    val productVariantId: UUID?,
    val name: String,
    val code: String?,
    val lastActiveVariant: Boolean,
    val activeFamilyMinimum: Boolean,
    val blockerCodes: List<String>,
    val dependencies: CatalogDeletionDependenciesDto,
    val previewVersion: String,
)
