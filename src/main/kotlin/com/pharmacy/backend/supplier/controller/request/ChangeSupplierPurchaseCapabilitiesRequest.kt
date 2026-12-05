package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ChangeSupplierPurchaseCapabilitiesRequest(
    val supplierRequestEnabled: Boolean,
    val directPurchaseEnabled: Boolean,
    @field:NotBlank @field:Size(max = 500) val changeReason: String,
    @field:Min(0) val versionToken: Long,
)
