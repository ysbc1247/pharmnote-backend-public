package com.pharmacy.backend.sales.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ReverseSalesTransactionRequest(
    @field:NotBlank(message = "{validation.reason.required}")
    @field:Size(max = 500, message = "{validation.reason.size}")
    val reason: String,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
