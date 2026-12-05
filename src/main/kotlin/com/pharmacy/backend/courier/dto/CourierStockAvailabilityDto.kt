package com.pharmacy.backend.courier.dto

import java.util.UUID

/** Read-only current stock, aggregated by Variant; completion still owns locked validation. */
data class CourierStockAvailabilityDto(
    val productVariantId: UUID,
    val requestedQuantity: Long,
    val currentStockQuantity: Int?,
    val shortageQuantity: Long?,
)
