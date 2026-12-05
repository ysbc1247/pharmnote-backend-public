package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryPaymentDto
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Schema(name = "VisitHistoryPaymentDto")
data class VisitHistoryPaymentResponse(
    val id: UUID,
    val originalPaymentId: UUID?,
    val salesTransactionId: UUID,
    val status: String,
    val amount: BigDecimal,
    val paidAt: Instant,
    val reference: String?,
) {
    companion object {
        fun from(dto: VisitHistoryPaymentDto) = VisitHistoryPaymentResponse(
            id = dto.id,
            originalPaymentId = dto.originalPaymentId,
            salesTransactionId = dto.salesTransactionId,
            status = dto.status,
            amount = dto.amount,
            paidAt = dto.paidAt,
            reference = dto.reference,
        )
    }
}
