package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableReport(
    val owners: List<InternalReceivableOwnerRow>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Long,
    val summary: InternalReceivableSummary,
    val filteredEntryCount: Long,
    val filteredAmountDelta: BigDecimal,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val timezone: String,
    val generatedAt: Instant,
)
