package com.pharmacy.backend.courier.dto

import java.time.Instant
import java.util.UUID

data class CourierUnshippedLineDto(
    val courierRequestId: UUID,
    val courierRequestDetailId: UUID,
    val accountId: UUID,
    val supplierId: UUID?,
    val productVariantId: UUID,
    val requestedQuantity: Int,
    val shippedQuantity: Int,
    val shortageQuantity: Int,
    val requestedAt: Instant,
    val completedAt: Instant?,
)
