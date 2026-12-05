package com.pharmacy.backend.catalog.controller.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class UpdateProductVariantRequest(
    @field:Size(max = 80)
    @field:Schema(description = "Legacy input accepted for compatibility; existing variant codes remain immutable.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    val sku: String? = null,
    @field:Size(max = 80)
    val variantCode: String? = null,
    @field:Size(max = 180)
    val variantName: String? = null,
    @field:NotBlank @field:Size(max = 180)
    val displayName: String,
    @field:Size(max = 300)
    val specificationText: String?,
    @field:Size(max = 100)
    val barcode: String?,
    @field:NotBlank @field:Size(max = 30)
    val baseUnit: String,
    @field:Min(1)
    val salesIncrementQuantity: Int,
    @field:Pattern(regexp = "active|inactive")
    val status: String,
    @field:Min(0)
    val versionToken: Long,
    @field:NotBlank @field:Size(max = 500)
    val changeReason: String,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Size(max = 180)
    val sizeOption: String? = null,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Min(0)
    val displayOrder: Int? = null,
)
