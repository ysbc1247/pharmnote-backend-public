package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class BulkCatalogPackUnitRequest(
    @field:NotBlank
    @field:Size(max = 80)
    val name: String,

    @field:Min(1)
    val conversionQuantity: Int,

    val defaultPurchase: Boolean = false,
    val purchaseEnabled: Boolean = true,
)
