package com.pharmacy.backend.transaction.dto

import java.time.Instant
import java.time.LocalDate

data class LedgerExportLine(
    val number: String?,
    val businessDate: LocalDate,
    val occurredAt: Instant,
    val accountName: String,
    val accountCode: String,
    val line: TransactionLedgerLine,
)
