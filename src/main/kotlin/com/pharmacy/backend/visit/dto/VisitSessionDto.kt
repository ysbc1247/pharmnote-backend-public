package com.pharmacy.backend.visit.dto

import java.time.Instant
import java.math.BigDecimal
import java.util.UUID

data class VisitSessionDto(
    val id: UUID,
    val accountId: UUID,
    val salesRepUserId: UUID,
    val visitScheduleId: UUID?,
    val status: String,
    val startedAt: Instant,
    val lastSavedAt: Instant,
    val finalizedAt: Instant?,
    val vehicleCheckedAt: Instant?,
    val preparationConfirmedAt: Instant?,
    val clientConfirmedAt: Instant?,
    val clientConfirmationMethod: String?,
    val signatureStorageKey: String?,
    val signatureSha256: String?,
    val restockCompletedAt: Instant?,
    val restockCompletedByUserId: UUID?,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val receivableBalanceAfter: BigDecimal?,
    val note: String?,
    val idempotencyKey: String?,
    val version: Long,
    val details: List<VisitSessionDetailDto> = emptyList(),
)
