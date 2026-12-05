package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.AccountFinancialSummaryDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class AccountFinancialSummaryResponse(
    val accountId: UUID,
    val accountName: String,
    val netSalesAmount: BigDecimal,
    val collectionAmount: BigDecimal,
    val initialReceivableAmount: BigDecimal?,
    val initialReceivableRegistered: Boolean,
    val currentReceivableAmount: BigDecimal,
    val currency: String,
    val asOfBusinessDate: LocalDate,
) {
    companion object {
        fun from(dto: AccountFinancialSummaryDto) = AccountFinancialSummaryResponse(
            accountId = dto.accountId,
            accountName = dto.accountName,
            netSalesAmount = dto.netSalesAmount,
            collectionAmount = dto.collectionAmount,
            initialReceivableAmount = dto.initialReceivableAmount,
            initialReceivableRegistered = dto.initialReceivableRegistered,
            currentReceivableAmount = dto.currentReceivableAmount,
            currency = dto.currency,
            asOfBusinessDate = dto.asOfBusinessDate,
        )
    }
}
