package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.constraints.Min

data class PreviewPackUnitChangeRequest(
    @field:Min(1)
    val conversionQuantity: Int,
)
