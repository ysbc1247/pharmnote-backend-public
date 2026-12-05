package com.pharmacy.backend.order.controller.response

import com.pharmacy.backend.order.dto.OrderRequestDto
import java.time.Instant
import java.util.UUID

data class OrderRequestResponse(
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
) {
    companion object {
        fun from(dto: OrderRequestDto): OrderRequestResponse = OrderRequestResponse(
            id = dto.id,
            accountId = dto.accountId,
            visitSessionId = dto.visitSessionId,
            visitSessionDetailId = dto.visitSessionDetailId,
            courierRequestDetailId = dto.courierRequestDetailId,
            productVariantId = dto.productVariantId,
            requestedQuantity = dto.requestedQuantity,
            fulfilledQuantity = dto.fulfilledQuantity,
            fulfillmentMethod = dto.fulfillmentMethod,
            status = dto.status,
            requestedAt = dto.requestedAt,
            resolvedAt = dto.resolvedAt,
            note = dto.note,
        )
    }
}
