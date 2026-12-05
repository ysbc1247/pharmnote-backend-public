package com.pharmacy.backend.visit.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class VisitHistoryItemDto(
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
    val lines: List<VisitHistoryLineDto>,
    val financialState: VisitHistoryFinancialStateDto? = null,
)
