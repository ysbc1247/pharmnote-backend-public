package com.pharmacy.backend.courier.dto

import java.time.LocalDate
import java.util.UUID

data class AdminCourierListQueryDto(
    val page: Int,
    val size: Int,
    val status: String?,
    val salesRepUserId: UUID?,
    val requestedFrom: LocalDate?,
    val requestedTo: LocalDate?,
    val search: String?,
    val accountId: UUID? = null,
    val stockShortageOnly: Boolean = false,
)
