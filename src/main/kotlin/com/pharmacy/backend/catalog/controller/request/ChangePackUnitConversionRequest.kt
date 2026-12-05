package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ChangePackUnitConversionRequest(
    @field:Min(1)
    val conversionQuantity: Int,

    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,

    @field:Min(0)
    val versionToken: Long,
)
