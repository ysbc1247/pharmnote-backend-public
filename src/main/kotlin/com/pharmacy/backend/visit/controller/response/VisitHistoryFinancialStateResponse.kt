package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitHistoryFinancialStateDto
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal

@Schema(name = "VisitHistoryFinancialStateDto")
data class VisitHistoryFinancialStateResponse(
    val salesStatus: String,
    val paymentStatus: String,
    val effectiveNetSalesAmount: BigDecimal?,
    val cancellationAmountDelta: BigDecimal?,
    val originalPaymentAmount: BigDecimal?,
    val effectivePaymentAmount: BigDecimal?,
    val transactions: List<VisitHistoryTransactionResponse>,
    val payments: List<VisitHistoryPaymentResponse>,
) {
    companion object {
        fun from(dto: VisitHistoryFinancialStateDto) = VisitHistoryFinancialStateResponse(
            salesStatus = dto.salesStatus,
            paymentStatus = dto.paymentStatus,
            effectiveNetSalesAmount = dto.effectiveNetSalesAmount,
            cancellationAmountDelta = dto.cancellationAmountDelta,
            originalPaymentAmount = dto.originalPaymentAmount,
            effectivePaymentAmount = dto.effectivePaymentAmount,
            transactions = dto.transactions.map(VisitHistoryTransactionResponse::from),
            payments = dto.payments.map(VisitHistoryPaymentResponse::from),
        )
    }
}
