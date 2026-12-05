package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.AccountFinancialSummaryPageDto
import java.time.LocalDate

data class AccountFinancialSummaryPageResponse(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val sort: String,
    val items: List<AccountFinancialSummaryResponse>,
    val totals: AccountFinancialSummaryTotalsResponse,
    val nextCursor: String?,
) {
    companion object {
        fun from(dto: AccountFinancialSummaryPageDto) = AccountFinancialSummaryPageResponse(
            fromDate = dto.fromDate,
            toDate = dto.toDate,
            sort = dto.sort,
            items = dto.items.map(AccountFinancialSummaryResponse::from),
            totals = AccountFinancialSummaryTotalsResponse.from(dto.totals),
            nextCursor = dto.nextCursor,
        )
    }
}
