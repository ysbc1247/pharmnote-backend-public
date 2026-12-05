package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class BulkCatalogFamilyCommandDto(
    val clientKey: String,
    val familyCode: String?,
    val name: String,
    val categoryId: UUID?,
    val displayOrder: Int,
    val memo: String?,
    val active: Boolean,
    val products: List<BulkCatalogProductCommandDto>,
)
