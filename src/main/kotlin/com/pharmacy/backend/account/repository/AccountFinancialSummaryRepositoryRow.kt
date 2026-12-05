package com.pharmacy.backend.account.repository

import java.math.BigDecimal
import java.util.UUID

data class AccountFinancialSummaryRepositoryRow(
    val accountId: UUID,
    val accountName: String,
    val netSalesAmount: BigDecimal,
    val collectionAmount: BigDecimal,
    val initialReceivableAmount: BigDecimal?,
    val initialReceivableRegistered: Boolean,
    val currentReceivableAmount: BigDecimal,
)
