package com.pharmacy.backend.sales.dto

import java.math.BigDecimal
import java.util.UUID

data class VehicleCourierHistoryLineDto(
    val id: UUID,
    val productVariantId: UUID,
    val productName: String?,
    val variantName: String?,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
)
