package com.pharmacy.backend.returninspection.controller.response

import com.pharmacy.backend.returninspection.dto.ReturnInspectionDto
import java.time.Instant
import java.util.UUID

data class ReturnInspectionResponse(
    val id: UUID,
    val salesTransactionDetailId: UUID,
    val stockLocationId: UUID,
    val productVariantId: UUID,
    val quantity: Int,
    val status: String,
    val inspectedByUserId: UUID?,
    val inspectedAt: Instant?,
    val reason: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(dto: ReturnInspectionDto): ReturnInspectionResponse =
            ReturnInspectionResponse(
                id = dto.id,
                salesTransactionDetailId = dto.salesTransactionDetailId,
                stockLocationId = dto.stockLocationId,
                productVariantId = dto.productVariantId,
                quantity = dto.quantity,
                status = dto.status,
                inspectedByUserId = dto.inspectedByUserId,
                inspectedAt = dto.inspectedAt,
                reason = dto.reason,
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt,
            )
    }
}
