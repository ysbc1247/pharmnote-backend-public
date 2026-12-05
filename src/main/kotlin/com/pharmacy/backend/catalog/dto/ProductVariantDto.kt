package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class ProductVariantDto(
    val id: UUID,
    val productId: UUID,
    val sku: String?,
    val variantCode: String?,
    val variantName: String?,
    val displayName: String,
    val specificationText: String?,
    val barcode: String?,
    val baseUnit: String,
    val salesIncrementQuantity: Int,
    val status: String,
    val versionToken: Long,
    val packUnits: List<PackUnitDto> = emptyList(),
    val sizeOption: String?,
    val displayOrder: Int,
)
