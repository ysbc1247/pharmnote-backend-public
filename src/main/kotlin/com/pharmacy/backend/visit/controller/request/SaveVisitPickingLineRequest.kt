package com.pharmacy.backend.visit.controller.request

import jakarta.validation.constraints.Min
import java.util.UUID

data class SaveVisitPickingLineRequest(
    val productVariantId: UUID,

    @field:Min(value = 0, message = "{validation.quantity.nonNegative}")
    val securedQuantity: Int,
)
