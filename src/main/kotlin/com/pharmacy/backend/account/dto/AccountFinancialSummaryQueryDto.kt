package com.pharmacy.backend.account.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate

data class AccountFinancialSummaryQueryDto(
    val actor: ActorDto,
    val fromDate: LocalDate?,
    val toDate: LocalDate?,
    val keyword: String?,
    val sido: String?,
    val sigungu: String?,
    val sort: String?,
    val cursor: String?,
    val limit: Int,
)
