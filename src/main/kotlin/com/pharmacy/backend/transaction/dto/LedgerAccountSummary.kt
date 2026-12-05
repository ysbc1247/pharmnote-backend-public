package com.pharmacy.backend.transaction.dto

data class LedgerAccountSummary(
    val accountName: String,
    val accountCode: String,
    val summary: TransactionLedgerSummary,
)
