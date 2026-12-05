package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryTransactionDto
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Schema(name = "VisitHistoryTransactionDto")
data class VisitHistoryTransactionResponse(
    val id: UUID,
    val number: String,
    val originalTransactionId: UUID?,
    val status: String,
    val transactionType: String,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val netSalesAmount: BigDecimal,
    val postedAt: Instant?,
    val reason: String?,
    val lines: List<VisitHistoryTransactionLineResponse>,
    val inventoryEvidence: String,
    val movements: List<VisitHistoryMovementResponse>,
) {
    companion object {
        fun from(dto: VisitHistoryTransactionDto) = VisitHistoryTransactionResponse(
            id = dto.id,
            number = dto.number,
            originalTransactionId = dto.originalTransactionId,
            status = dto.status,
            transactionType = dto.transactionType,
            saleAmount = dto.saleAmount,
            returnAmount = dto.returnAmount,
            netSalesAmount = dto.netSalesAmount,
            postedAt = dto.postedAt,
            reason = dto.reason,
            lines = dto.lines.map(VisitHistoryTransactionLineResponse::from),
            inventoryEvidence = dto.inventoryEvidence,
            movements = dto.movements.map(VisitHistoryMovementResponse::from),
        )
    }
}
