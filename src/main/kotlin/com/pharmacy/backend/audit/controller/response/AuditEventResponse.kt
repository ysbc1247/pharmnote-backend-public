package com.pharmacy.backend.audit.controller.response

import com.pharmacy.backend.audit.dto.AuditEventDto
import java.time.Instant
import java.util.UUID

data class AuditEventResponse(
    val id: UUID,
    val actorUserId: UUID?,
    val action: String,
    val entityType: String,
    val entityId: UUID?,
    val correlationId: String,
    val metadata: Map<String, String>,
    val occurredAt: Instant,
) {
    companion object {
        fun from(dto: AuditEventDto): AuditEventResponse =
            AuditEventResponse(
                id = dto.id,
                actorUserId = dto.actorUserId,
                action = dto.action,
                entityType = dto.entityType,
                entityId = dto.entityId,
                correlationId = dto.correlationId,
                metadata = dto.metadata,
                occurredAt = dto.occurredAt,
            )
    }
}
