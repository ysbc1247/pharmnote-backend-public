package com.pharmacy.backend.catalog.dto

data class BulkCreateCatalogResultDto(
    val families: List<Pair<String, ProductFamilyDto>>,
    val products: List<Pair<String, ProductDto>>,
    val createdVariantCount: Int,
    val createdPackUnitCount: Int,
)
