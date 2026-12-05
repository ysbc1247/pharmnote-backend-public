package com.pharmacy.backend.courier.dto

import java.util.UUID

data class CompleteCourierRequestLineCommandDto(
    val courierRequestDetailId: UUID,
    val shippedQuantity: Int,
    val shortageQuantity: Int,
)
