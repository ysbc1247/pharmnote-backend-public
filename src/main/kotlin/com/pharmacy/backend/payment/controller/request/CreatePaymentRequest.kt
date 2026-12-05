package com.pharmacy.backend.payment.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CreatePaymentRequest(
    val accountId: UUID,
    val salesTransactionId: UUID?,

    @field:Pattern(
        regexp = "cash|bank_transfer|card|other",
        message = "{validation.paymentMethod.invalid}",
    )
    val paymentMethod: String,

    @field:DecimalMin(value = "1", message = "{validation.amount.positive}")
    @field:jakarta.validation.constraints.Digits(integer = 18, fraction = 0)
    val amount: BigDecimal,

    val paidAt: Instant,

    @field:Size(max = 200, message = "{validation.reference.size}")
    val reference: String?,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
