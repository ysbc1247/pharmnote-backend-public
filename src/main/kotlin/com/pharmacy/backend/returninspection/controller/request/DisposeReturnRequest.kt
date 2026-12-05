package com.pharmacy.backend.returninspection.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.util.UUID

data class DisposeReturnRequest(
    @field:Pattern(
        regexp = "available|disposed",
        message = "{validation.disposition.invalid}",
    )
    val disposition: String,

    val destinationStockLocationId: UUID?,

    @field:NotBlank(message = "{validation.reason.required}")
    @field:Size(max = 500, message = "{validation.reason.size}")
    val reason: String,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
