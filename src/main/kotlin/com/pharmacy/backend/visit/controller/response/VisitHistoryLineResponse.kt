package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryLineDto
import java.math.BigDecimal
import java.util.UUID

data class VisitHistoryLineResponse(
    val id: UUID,
    val productVariantId: UUID,
    val productName: String,
    val variantName: String,
    val lineType: String,
    val quantity: Int,
    val backorderQuantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
) {
    companion object {
        fun from(dto: VisitHistoryLineDto) = VisitHistoryLineResponse(
            id = dto.id,
            productVariantId = dto.productVariantId,
            productName = dto.productName,
            variantName = dto.variantName,
            lineType = dto.lineType,
            quantity = dto.quantity,
            backorderQuantity = dto.backorderQuantity,
            unitPrice = dto.unitPrice,
            amount = dto.amount,
        )
    }
}
