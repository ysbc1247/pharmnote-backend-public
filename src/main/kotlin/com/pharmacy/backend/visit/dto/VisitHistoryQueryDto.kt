package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate
import java.util.UUID

data class VisitHistoryQueryDto(
    val actor: ActorDto,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val accountId: UUID?,
    val page: Int,
    val size: Int,
)
