package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class CatalogDeletionDependenciesDto(
    val variants: Long,
    val packUnits: Long,
    val productPrices: Long,
    val supplierMappings: Long,
    val supplierPrices: Long,
    val accountMappings: Long,
)
