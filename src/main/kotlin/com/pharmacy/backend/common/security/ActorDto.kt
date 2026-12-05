package com.pharmacy.backend.common.security

import java.util.UUID

data class ActorDto(
    val tenantId: UUID,
    val userId: UUID,
    val role: String,
    val roles: Set<String> = setOf(role),
)
