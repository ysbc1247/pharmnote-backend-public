package com.pharmacy.backend.schedule.controller.request

import jakarta.validation.constraints.Size
import java.time.LocalDate

data class UpdateVisitScheduleRequest(
    val scheduledDate: LocalDate,

    @field:Size(max = 500, message = "{validation.note.size}")
    val note: String?,
)
