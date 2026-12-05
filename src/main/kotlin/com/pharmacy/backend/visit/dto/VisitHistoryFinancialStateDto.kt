package com.pharmacy.backend.visit.dto

import java.util.UUID
import java.math.BigDecimal
import java.time.Instant

data class VisitHistoryFinancialStateDto(
    val salesStatus: String,
    val paymentStatus: String,
    val effectiveNetSalesAmount: BigDecimal?,
    val cancellationAmountDelta: BigDecimal?,
    val originalPaymentAmount: BigDecimal?,
    val effectivePaymentAmount: BigDecimal?,
    val transactions: List<VisitHistoryTransactionDto>,
    val payments: List<VisitHistoryPaymentDto>,
)
