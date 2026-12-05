package com.pharmacy.backend.order.dto

import java.time.Instant
import java.util.UUID

data class OrderRequestDto(
    val id: UUID,
    val accountId: UUID,
    val visitSessionId: UUID?,
    val visitSessionDetailId: UUID?,
    val courierRequestDetailId: UUID?,
    val productVariantId: UUID,
    val requestedQuantity: Int,
    val fulfilledQuantity: Int,
    val fulfillmentMethod: String?,
    val status: String,
    val requestedAt: Instant,
    val resolvedAt: Instant?,
    val note: String?,
)
