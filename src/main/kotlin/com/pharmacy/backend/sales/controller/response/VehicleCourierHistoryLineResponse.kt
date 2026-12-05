package com.pharmacy.backend.sales.controller.response

import com.pharmacy.backend.sales.dto.VehicleCourierHistoryLineDto
import java.math.BigDecimal
import java.util.UUID

data class VehicleCourierHistoryLineResponse(
    val id: UUID,
    val productVariantId: UUID,
    val productName: String?,
    val variantName: String?,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
) {
    companion object {
        fun from(dto: VehicleCourierHistoryLineDto): VehicleCourierHistoryLineResponse = VehicleCourierHistoryLineResponse(
            id = dto.id,
            productVariantId = dto.productVariantId,
            productName = dto.productName,
            variantName = dto.variantName,
            quantity = dto.quantity,
            unitPrice = dto.unitPrice,
            amount = dto.amount,
        )
    }
}
