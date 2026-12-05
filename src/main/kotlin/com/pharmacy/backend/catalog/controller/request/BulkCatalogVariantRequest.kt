package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class BulkCatalogVariantRequest(
    @field:Size(max = 80)
    val sku: String? = null,

    @field:Size(max = 80)
    val variantCode: String? = null,

    @field:Size(max = 180)
    val variantName: String? = null,

    @field:NotBlank
    @field:Size(max = 180)
    val displayName: String,

    @field:Size(max = 300)
    val specificationText: String? = null,

    @field:Size(max = 100)
    val barcode: String? = null,

    @field:NotBlank
    @field:Size(max = 30)
    val baseUnit: String,

    @field:Min(1)
    val salesIncrementQuantity: Int = 1,

    @field:Valid
    @field:Size(max = 20)
    val packUnits: List<BulkCatalogPackUnitRequest> = emptyList(),

    @field:Size(max = 180)
    val sizeOption: String? = null,
)
