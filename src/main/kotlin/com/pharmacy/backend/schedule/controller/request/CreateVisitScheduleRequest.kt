package com.pharmacy.backend.schedule.controller.request

import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.util.UUID

data class CreateVisitScheduleRequest(
    val accountId: UUID,

    val scheduledDate: LocalDate,

    @field:Size(max = 500, message = "{validation.note.size}")
    val note: String?,
)
