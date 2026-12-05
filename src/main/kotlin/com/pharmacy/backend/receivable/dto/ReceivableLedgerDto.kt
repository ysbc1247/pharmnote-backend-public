package com.pharmacy.backend.receivable.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ReceivableLedgerDto(
    val id: UUID,
    val accountId: UUID,
    val salesTransactionId: UUID?,
    val paymentId: UUID?,
    val currentOwnerUserId: UUID,
    val sourceType: String,
    val sourceId: UUID,
    val entryType: String,
    val signedAmount: BigDecimal,
    val balanceAfter: BigDecimal,
    val effectiveBusinessDate: LocalDate,
    val occurredAt: Instant,
    val idempotencyKey: String,
    val note: String?,
    val createdByUserId: UUID,
    val createdAt: Instant,
)
