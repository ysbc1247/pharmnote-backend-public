package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class StartVisitSessionCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val visitScheduleId: UUID?,
    val note: String?,
    val idempotencyKey: String,
)
