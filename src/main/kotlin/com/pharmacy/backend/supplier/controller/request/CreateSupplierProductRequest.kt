package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.Size
import java.util.UUID

data class CreateSupplierProductRequest(
    val productId: UUID,

    @field:Size(max = 100)
    val supplierProductCode: String?,

    @field:Size(max = 180)
    val supplierProductName: String?,

    val courierDirectEnabled: Boolean = false,
)
