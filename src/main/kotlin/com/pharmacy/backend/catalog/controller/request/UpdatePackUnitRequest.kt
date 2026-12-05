package com.pharmacy.backend.catalog.controller.request

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class UpdatePackUnitRequest(
    @field:NotBlank @field:Size(max = 80)
    val name: String,
    @field:Min(1)
    val conversionQuantity: Int,
    val defaultPurchase: Boolean,
    @field:Pattern(regexp = "active|inactive")
    val status: String,
    @field:Min(0)
    val versionToken: Long,
    @field:NotBlank @field:Size(max = 500)
    val changeReason: String,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Size(min = 1, max = 20)
    val unitCode: String? = null,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    val purchaseEnabled: Boolean? = null,

    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @field:Min(0)
    val displayOrder: Int? = null,
)
