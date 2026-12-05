package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal
import java.time.LocalDate

data class UpdateFutureSupplierProductPriceRequest(
    @field:DecimalMin("0")
    val purchaseBaseUnitPrice: BigDecimal,

    val effectiveFrom: LocalDate,

    @field:NotBlank
    val changeReason: String,
)
