package com.pharmacy.backend.audit.dto

import java.time.Instant
import java.util.UUID

data class AuditEventDto(
    val id: UUID,
    val actorUserId: UUID?,
    val action: String,
    val entityType: String,
    val entityId: UUID?,
    val correlationId: String,
    val metadata: Map<String, String>,
    val occurredAt: Instant,
)
