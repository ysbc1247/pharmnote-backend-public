package com.pharmacy.backend.catalog.dto

data class BulkCatalogVariantCommandDto(
    val sku: String? = null,
    val variantCode: String?,
    val variantName: String?,
    val displayName: String,
    val specificationText: String?,
    val barcode: String?,
    val baseUnit: String,
    val salesIncrementQuantity: Int,
    val packUnits: List<BulkCatalogPackUnitCommandDto>,
    val sizeOption: String? = null,
)
