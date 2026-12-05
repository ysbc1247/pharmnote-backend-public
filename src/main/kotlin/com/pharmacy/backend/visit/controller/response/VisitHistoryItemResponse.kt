package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryItemDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class VisitHistoryItemResponse(
    val visitSessionId: UUID,
    val accountId: UUID,
    val accountName: String,
    val finalizedAt: Instant,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val netSalesAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val receivableBalanceAfter: BigDecimal?,
    val itemCount: Int,
    val lines: List<VisitHistoryLineResponse>,
    val financialState: VisitHistoryFinancialStateResponse?,
) {
    companion object {
        fun from(dto: VisitHistoryItemDto) = VisitHistoryItemResponse(
            visitSessionId = dto.visitSessionId,
            accountId = dto.accountId,
            accountName = dto.accountName,
            finalizedAt = dto.finalizedAt,
            saleAmount = dto.saleAmount,
            returnAmount = dto.returnAmount,
            netSalesAmount = dto.netSalesAmount,
            paymentAmount = dto.paymentAmount,
            receivableBalanceAfter = dto.receivableBalanceAfter,
            itemCount = dto.itemCount,
            lines = dto.lines.map(VisitHistoryLineResponse::from),
            financialState = dto.financialState?.let(VisitHistoryFinancialStateResponse::from),
        )
    }
}
