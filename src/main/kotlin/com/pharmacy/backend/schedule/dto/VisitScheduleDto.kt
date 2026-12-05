package com.pharmacy.backend.schedule.dto

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class VisitScheduleDto(
    val id: UUID,
    val accountId: UUID,
    val ownerUserId: UUID,
    val scheduledDate: LocalDate,
    val note: String?,
    val status: String,
    val completionType: String?,
    val completedAt: Instant?,
    val completedByUserId: UUID?,
    val salesTransactionId: UUID?,
    val cancellationReason: String?,
    val cancelledAt: Instant?,
    val cancelledByUserId: UUID?,
    val createdByUserId: UUID,
    val createdAt: Instant,
    val updatedAt: Instant,
)
