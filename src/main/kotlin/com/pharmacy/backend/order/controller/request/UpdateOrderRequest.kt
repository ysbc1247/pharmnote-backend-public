package com.pharmacy.backend.order.controller.request

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class UpdateOrderRequest(
    @field:Min(value = 0, message = "{validation.quantity.nonNegative}")
    val fulfilledQuantity: Int,

    @field:Pattern(
        regexp = "revisit|courier|undecided|cancelled",
        message = "{validation.fulfillmentMethod.invalid}",
    )
    val fulfillmentMethod: String?,

    @field:Pattern(
        regexp = "open|partially_fulfilled|fulfilled|cancelled",
        message = "{validation.status.invalid}",
    )
    val status: String,

    @field:Size(max = 500, message = "{validation.note.size}")
    val note: String?,
)
