package com.pharmacy.backend.catalog.controller.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreatePackUnitRequest(
    @field:NotBlank(message = "{validation.packUnit.name.required}")
    @field:Size(max = 80, message = "{validation.packUnit.name.size}")
    val name: String,

    @field:Min(value = 1, message = "{validation.quantity.positive}")
    val conversionQuantity: Int,

    val defaultPurchase: Boolean,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Size(min = 1, max = 20)
    val unitCode: String? = null,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    val purchaseEnabled: Boolean? = null,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Min(0)
    val displayOrder: Int? = null,
)
