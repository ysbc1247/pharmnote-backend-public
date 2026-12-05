package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class UpsertSupplierProductRequest(
    @field:Size(max = 100, message = "{validation.supplierProduct.code.size}")
    val supplierProductCode: String?,

    @field:Size(max = 180, message = "{validation.supplierProduct.name.size}")
    val supplierProductName: String?,

    val courierDirectEnabled: Boolean = false,

    @field:Pattern(regexp = "active|inactive", message = "{validation.status.invalid}")
    val status: String,

    @field:Min(0)
    val versionToken: Long,

    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,
)
