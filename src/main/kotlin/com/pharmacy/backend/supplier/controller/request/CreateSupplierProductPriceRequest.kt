package com.pharmacy.backend.supplier.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal
import java.time.LocalDate

data class CreateSupplierProductPriceRequest(
    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val purchaseBaseUnitPrice: BigDecimal,

    val effectiveFrom: LocalDate,

    val effectiveTo: LocalDate? = null,

    @field:NotBlank
    val changeReason: String,
)
