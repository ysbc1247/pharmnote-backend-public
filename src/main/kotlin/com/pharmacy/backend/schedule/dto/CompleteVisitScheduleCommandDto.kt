package com.pharmacy.backend.schedule.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CompleteVisitScheduleCommandDto(
    val actor: ActorDto,
    val scheduleId: UUID,
)
