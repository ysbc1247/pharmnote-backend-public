package com.pharmacy.backend.schedule.controller.response

import com.pharmacy.backend.schedule.dto.VisitScheduleDto
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class VisitScheduleResponse(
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
) {
    companion object {
        fun from(dto: VisitScheduleDto): VisitScheduleResponse = VisitScheduleResponse(
            id = dto.id,
            accountId = dto.accountId,
            ownerUserId = dto.ownerUserId,
            scheduledDate = dto.scheduledDate,
            note = dto.note,
            status = dto.status,
            completionType = dto.completionType,
            completedAt = dto.completedAt,
            completedByUserId = dto.completedByUserId,
            salesTransactionId = dto.salesTransactionId,
            cancellationReason = dto.cancellationReason,
            cancelledAt = dto.cancelledAt,
            cancelledByUserId = dto.cancelledByUserId,
            createdByUserId = dto.createdByUserId,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
        )
    }
}
