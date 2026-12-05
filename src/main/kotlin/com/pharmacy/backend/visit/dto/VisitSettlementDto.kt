package com.pharmacy.backend.visit.dto

import java.math.BigDecimal
import java.util.UUID

data class VisitSettlementDto(
    val visitSessionId: UUID,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
    val netSalesAmount: BigDecimal,
    val currentReceivableBalance: BigDecimal,
    val suggestedPaymentAmount: BigDecimal,
    val paymentSuggestionSource: String? = null,
    val paymentSuggestionBaseAmount: BigDecimal? = null,
    val paymentSuggestionCapped: Boolean = false,
)
