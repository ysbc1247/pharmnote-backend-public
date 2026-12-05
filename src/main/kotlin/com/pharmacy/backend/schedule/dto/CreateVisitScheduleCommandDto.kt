package com.pharmacy.backend.schedule.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate
import java.util.UUID

data class CreateVisitScheduleCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val scheduledDate: LocalDate,
    val note: String?,
)
