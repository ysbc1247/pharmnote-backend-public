package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.AccountFinancialSummaryTotalsDto
import java.math.BigDecimal
import java.time.LocalDate

data class AccountFinancialSummaryTotalsResponse(
    val resultCount: Long,
    val netSalesAmount: BigDecimal,
    val collectionAmount: BigDecimal,
    val currentReceivableAmount: BigDecimal,
    val currency: String,
    val asOfBusinessDate: LocalDate,
) {
    companion object {
        fun from(dto: AccountFinancialSummaryTotalsDto) = AccountFinancialSummaryTotalsResponse(
            resultCount = dto.resultCount,
            netSalesAmount = dto.netSalesAmount,
            collectionAmount = dto.collectionAmount,
            currentReceivableAmount = dto.currentReceivableAmount,
            currency = dto.currency,
            asOfBusinessDate = dto.asOfBusinessDate,
        )
    }
}
