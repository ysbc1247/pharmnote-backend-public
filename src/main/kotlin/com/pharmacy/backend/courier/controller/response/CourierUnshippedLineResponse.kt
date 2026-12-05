package com.pharmacy.backend.courier.controller.response

import com.pharmacy.backend.courier.dto.CourierUnshippedLineDto
import java.time.Instant
import java.util.UUID

data class CourierUnshippedLineResponse(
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
) {
    companion object {
        fun from(dto: CourierUnshippedLineDto) = CourierUnshippedLineResponse(
            courierRequestId = dto.courierRequestId,
            courierRequestDetailId = dto.courierRequestDetailId,
            accountId = dto.accountId,
            supplierId = dto.supplierId,
            productVariantId = dto.productVariantId,
            requestedQuantity = dto.requestedQuantity,
            shippedQuantity = dto.shippedQuantity,
            shortageQuantity = dto.shortageQuantity,
            requestedAt = dto.requestedAt,
            completedAt = dto.completedAt,
        )
    }
}
