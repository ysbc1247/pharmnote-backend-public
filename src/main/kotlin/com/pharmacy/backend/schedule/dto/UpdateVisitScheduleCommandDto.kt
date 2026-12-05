package com.pharmacy.backend.schedule.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate
import java.util.UUID

data class UpdateVisitScheduleCommandDto(
    val actor: ActorDto,
    val scheduleId: UUID,
    val scheduledDate: LocalDate,
    val note: String?,
)
