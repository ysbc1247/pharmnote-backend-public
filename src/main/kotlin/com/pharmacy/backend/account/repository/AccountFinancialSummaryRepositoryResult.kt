package com.pharmacy.backend.account.repository

import java.math.BigDecimal

data class AccountFinancialSummaryRepositoryResult(
    val rows: List<AccountFinancialSummaryRepositoryRow>,
    val totalCount: Long,
    val totalNetSalesAmount: BigDecimal,
    val totalCollectionAmount: BigDecimal,
    val totalCurrentReceivableAmount: BigDecimal,
)
