package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class BulkCreateSuppliersRequest(
    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,

    @field:Valid
    @field:Size(min = 1, max = 50)
    val suppliers: List<BulkSupplierRequest>,
)
