package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class ChangeSupplierStatusRequest(
    @field:Pattern(regexp = "active|inactive", message = "{validation.status.invalid}")
    val status: String,

    @field:Min(0)
    val versionToken: Long,

    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,
)
