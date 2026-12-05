package com.pharmacy.backend.order.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpdateOrderRequestCommandDto(
    val actor: ActorDto,
    val requestId: UUID,
    val fulfilledQuantity: Int,
    val fulfillmentMethod: String?,
    val status: String,
    val note: String?,
)
