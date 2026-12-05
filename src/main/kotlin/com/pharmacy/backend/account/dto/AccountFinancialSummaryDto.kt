package com.pharmacy.backend.account.dto

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class AccountFinancialSummaryDto(
    val accountId: UUID,
    val accountName: String,
    val netSalesAmount: BigDecimal,
    val collectionAmount: BigDecimal,
    val initialReceivableAmount: BigDecimal?,
    val initialReceivableRegistered: Boolean,
    val currentReceivableAmount: BigDecimal,
    val currency: String,
    val asOfBusinessDate: LocalDate,
)
