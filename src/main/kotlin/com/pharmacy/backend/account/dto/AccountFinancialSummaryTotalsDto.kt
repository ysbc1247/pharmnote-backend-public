package com.pharmacy.backend.account.dto

import java.math.BigDecimal
import java.time.LocalDate

data class AccountFinancialSummaryTotalsDto(
    val resultCount: Long,
    val netSalesAmount: BigDecimal,
    val collectionAmount: BigDecimal,
    val currentReceivableAmount: BigDecimal,
    val currency: String,
    val asOfBusinessDate: LocalDate,
)
