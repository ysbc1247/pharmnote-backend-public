package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitSettlementDto
import java.math.BigDecimal
import java.util.UUID

data class VisitSettlementResponse(
    val visitSessionId: UUID,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
    val netSalesAmount: BigDecimal,
    val currentReceivableBalance: BigDecimal,
    val suggestedPaymentAmount: BigDecimal,
    val paymentSuggestionSource: String?,
    val paymentSuggestionBaseAmount: BigDecimal?,
    val paymentSuggestionCapped: Boolean,
) {
    companion object {
        fun from(dto: VisitSettlementDto) = VisitSettlementResponse(
            visitSessionId = dto.visitSessionId,
            saleAmount = dto.saleAmount,
            returnAmount = dto.returnAmount,
            sampleAmount = dto.sampleAmount,
            netSalesAmount = dto.netSalesAmount,
            currentReceivableBalance = dto.currentReceivableBalance,
            suggestedPaymentAmount = dto.suggestedPaymentAmount,
            paymentSuggestionSource = dto.paymentSuggestionSource,
            paymentSuggestionBaseAmount = dto.paymentSuggestionBaseAmount,
            paymentSuggestionCapped = dto.paymentSuggestionCapped,
        )
    }
}
