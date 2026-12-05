package com.pharmacy.backend.schedule.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.Size

data class BulkCreateVisitSchedulesRequest(
    @field:Valid
    @field:Size(min = 1, max = 100)
    val items: List<CreateVisitScheduleRequest>,
)
