package com.pharmacy.backend.courier.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CreateCourierRequestCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val fulfillmentSourceType: String,
    val supplierId: UUID?,
    val fulfillmentStockLocationId: UUID?,
    val lines: List<CourierRequestLineCommandDto>,
    val note: String?,
    val idempotencyKey: String,
)
