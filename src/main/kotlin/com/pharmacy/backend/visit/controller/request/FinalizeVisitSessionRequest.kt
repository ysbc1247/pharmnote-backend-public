package com.pharmacy.backend.visit.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class FinalizeVisitSessionRequest(
    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val discountAmount: BigDecimal,

    @field:Pattern(
        regexp = "cash|bank_transfer|card|other",
        message = "{validation.paymentMethod.invalid}",
    )
    val paymentMethod: String?,

    @field:DecimalMin(value = "1", message = "{validation.amount.positive}")
    val paymentAmount: BigDecimal?,

    @field:Size(max = 1000, message = "{validation.transactionNote.size}")
    val note: String?,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
