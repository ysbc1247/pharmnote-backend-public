package com.pharmacy.backend.schedule.dto

import java.time.LocalDate
import java.util.UUID

data class VisitScheduleFilterDto(
    val fromDate: LocalDate?,
    val toDate: LocalDate?,
    val ownerUserId: UUID?,
    val status: String?,
)
