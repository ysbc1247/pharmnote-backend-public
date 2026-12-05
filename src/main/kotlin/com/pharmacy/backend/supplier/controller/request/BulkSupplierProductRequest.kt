package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class BulkSupplierProductRequest(
    val productId: UUID,

    @field:Size(max = 100)
    val supplierProductCode: String? = null,

    @field:Size(max = 180)
    val supplierProductName: String? = null,

    val courierDirectEnabled: Boolean = false,

    @field:DecimalMin("0")
    val purchaseBaseUnitPrice: BigDecimal? = null,

    val priceEffectiveFrom: LocalDate? = null,
)
