package com.pharmacy.backend.courier.controller.response

import com.pharmacy.backend.courier.dto.CourierStockAvailabilityDto
import java.util.UUID

data class CourierStockAvailabilityResponse(
    val productVariantId: UUID,
    val requestedQuantity: Long,
    val currentStockQuantity: Int?,
    val shortageQuantity: Long?,
) {
    companion object {
        fun from(dto: CourierStockAvailabilityDto) = CourierStockAvailabilityResponse(
            dto.productVariantId, dto.requestedQuantity, dto.currentStockQuantity, dto.shortageQuantity,
        )
    }
}
