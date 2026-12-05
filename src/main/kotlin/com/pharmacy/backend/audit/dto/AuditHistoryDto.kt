package com.pharmacy.backend.audit.dto

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class AuditHistoryQueryDto(
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val size: Int = 20,
    val cursor: String? = null,
    val page: Int = 0,
)

data class AuditHistoryChangeDto(val field: String, val label: String, val before: String?, val after: String?)

data class AuditHistoryItemDto(
    val id: UUID,
    val actorUserId: UUID?,
    val actorName: String?,
    val action: String,
    val eventCategory: String,
    val outcome: String,
    val entityType: String,
    val entityId: UUID,
    val correlationId: String,
    val occurredAt: Instant,
    val dataClassification: String,
    val summary: String,
    val changes: List<AuditHistoryChangeDto>,
)

data class AuditHistoryPageDto(
    val items: List<AuditHistoryItemDto>,
    val nextCursor: String?,
    val from: LocalDate,
    val to: LocalDate,
    val restrictedHistoryAvailable: Boolean,
)
