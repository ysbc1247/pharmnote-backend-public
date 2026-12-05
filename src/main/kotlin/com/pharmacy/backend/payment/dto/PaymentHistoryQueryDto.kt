package com.pharmacy.backend.payment.dto

import java.time.LocalDate
import java.util.UUID

data class PaymentHistoryQueryDto(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val channel: String = "all",
    val accountId: UUID? = null,
    val search: String? = null,
    val sourceType: String = "all",
    val cursor: String? = null,
    val limit: Int = 20,
)
