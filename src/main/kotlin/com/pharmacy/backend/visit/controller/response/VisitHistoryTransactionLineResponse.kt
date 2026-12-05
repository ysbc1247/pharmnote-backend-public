package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryTransactionLineDto
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

@Schema(name = "VisitHistoryTransactionLineDto")
data class VisitHistoryTransactionLineResponse(
    val id: UUID,
    val visitDetailId: UUID?,
    val productVariantId: UUID,
    val productName: String,
    val variantName: String,
    val lineType: String,
    val quantity: Int,
    val effectiveQuantity: Int?,
) {
    companion object {
        fun from(dto: VisitHistoryTransactionLineDto) = VisitHistoryTransactionLineResponse(
            id = dto.id,
            visitDetailId = dto.visitDetailId,
            productVariantId = dto.productVariantId,
            productName = dto.productName,
            variantName = dto.variantName,
            lineType = dto.lineType,
            quantity = dto.quantity,
            effectiveQuantity = dto.effectiveQuantity,
        )
    }
}
