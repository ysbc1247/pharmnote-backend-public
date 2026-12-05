package com.pharmacy.backend.receivable.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ReceivableEntryCommandDto(
    val tenantId: UUID,
    val accountId: UUID,
    val salesTransactionId: UUID?,
    val paymentId: UUID?,
    val entryType: String,
    val signedAmount: BigDecimal,
    val occurredAt: Instant,
    val idempotencyKey: String,
    val note: String?,
    val createdByUserId: UUID,
    val sourceType: String? = null,
    val sourceId: UUID? = null,
    val ledgerGroupId: UUID? = null,
    val effectiveBusinessDate: LocalDate? = null,
    val groupSequenceNo: Int = 1,
)
