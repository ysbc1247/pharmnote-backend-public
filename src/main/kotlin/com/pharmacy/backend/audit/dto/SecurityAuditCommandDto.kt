package com.pharmacy.backend.audit.dto

import java.util.UUID

data class SecurityAuditCommandDto(
    val tenantId: UUID,
    val actorUserId: UUID?,
    val action: String,
    val entityType: String,
    val entityId: UUID?,
    val metadata: Map<String, String> = emptyMap(),
    val idempotencyKey: String? = null,
    val payloadHash: String? = null,
    val resultReferenceId: UUID? = null,
)
