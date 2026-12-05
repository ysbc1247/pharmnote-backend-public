package com.pharmacy.backend.schedule.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CancelVisitScheduleCommandDto(
    val actor: ActorDto,
    val scheduleId: UUID,
    val reason: String,
)
