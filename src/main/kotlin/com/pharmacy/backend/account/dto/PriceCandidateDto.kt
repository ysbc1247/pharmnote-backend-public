package com.pharmacy.backend.account.dto

import java.math.BigDecimal
import java.time.LocalDate

data class PriceCandidateDto(
    val source: String,
    val price: BigDecimal,
    val effectiveDate: LocalDate,
)
