package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class ChangeCatalogStatusRequest(
    @field:Pattern(regexp = "active|inactive")
    val status: String,

    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,

    @field:Min(0)
    val versionToken: Long,
)
