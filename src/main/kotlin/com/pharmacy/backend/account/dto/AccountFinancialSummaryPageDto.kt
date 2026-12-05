package com.pharmacy.backend.account.dto

import java.time.LocalDate

data class AccountFinancialSummaryPageDto(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val sort: String,
    val items: List<AccountFinancialSummaryDto>,
    val totals: AccountFinancialSummaryTotalsDto,
    val nextCursor: String?,
)
