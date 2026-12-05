package com.pharmacy.backend.schedule.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CancelVisitScheduleRequest(
    @field:NotBlank
    @field:Size(max = 500)
    val reason: String,
)
