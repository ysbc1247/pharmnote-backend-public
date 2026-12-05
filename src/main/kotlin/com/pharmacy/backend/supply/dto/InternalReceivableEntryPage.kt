package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableEntryPage(
    val items: List<InternalReceivableEntryRow>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Long,
    val amountDelta: BigDecimal,
    val owner: InternalReceivableOwnerRow,
    val timezone: String,
    val generatedAt: Instant,
)
