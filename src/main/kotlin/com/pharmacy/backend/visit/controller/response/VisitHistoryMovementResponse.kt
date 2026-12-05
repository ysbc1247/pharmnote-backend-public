package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryMovementDto
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

@Schema(name = "VisitHistoryMovementDto")
data class VisitHistoryMovementResponse(
    val id: UUID,
    val transactionId: UUID,
    val transactionLineId: UUID?,
    val originalMovementId: UUID?,
    val productVariantId: UUID,
    val stockLocationId: UUID,
    val stockLocationName: String?,
    val quantityDelta: Int,
    val occurredAt: Instant,
) {
    companion object {
        fun from(dto: VisitHistoryMovementDto) = VisitHistoryMovementResponse(
            id = dto.id,
            transactionId = dto.transactionId,
            transactionLineId = dto.transactionLineId,
            originalMovementId = dto.originalMovementId,
            productVariantId = dto.productVariantId,
            stockLocationId = dto.stockLocationId,
            stockLocationName = dto.stockLocationName,
            quantityDelta = dto.quantityDelta,
            occurredAt = dto.occurredAt,
        )
    }
}
