package com.pharmacy.backend.courier.controller.request

import jakarta.validation.constraints.Min
import java.util.UUID

data class CompleteCourierRequestLineRequest(
    val courierRequestDetailId: UUID,
    @field:Min(0)
    val shippedQuantity: Int,
    @field:Min(0)
    val shortageQuantity: Int,
)
