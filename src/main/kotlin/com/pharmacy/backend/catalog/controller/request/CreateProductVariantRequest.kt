package com.pharmacy.backend.catalog.controller.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateProductVariantRequest(
    @field:Size(max = 80, message = "{validation.sku.size}")
    @field:Schema(description = "Legacy input accepted for compatibility; the server generates the new variant code.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    val sku: String? = null,

    @field:Size(max = 80, message = "{validation.sku.size}")
    val variantCode: String? = null,

    @field:Size(max = 180, message = "{validation.variant.name.size}")
    val variantName: String? = null,

    @field:NotBlank(message = "{validation.variant.name.required}")
    @field:Size(max = 180, message = "{validation.variant.name.size}")
    val displayName: String,

    @field:Size(max = 300, message = "{validation.specification.size}")
    val specificationText: String?,

    @field:Size(max = 100, message = "{validation.barcode.size}")
    val barcode: String?,

    @field:NotBlank(message = "{validation.baseUnit.required}")
    @field:Size(max = 30, message = "{validation.baseUnit.size}")
    val baseUnit: String,

    @field:Min(value = 1, message = "{validation.quantity.positive}")
    val salesIncrementQuantity: Int,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Size(max = 180)
    val sizeOption: String? = null,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Min(0)
    val displayOrder: Int? = null,

    @field:Size(min = 1, max = 120)
    val idempotencyKey: String? = null,
)
