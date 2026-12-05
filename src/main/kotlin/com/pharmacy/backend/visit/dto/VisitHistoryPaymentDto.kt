package com.pharmacy.backend.visit.dto

import java.util.UUID
import java.math.BigDecimal
import java.time.Instant

data class VisitHistoryPaymentDto(
    val id: UUID,
    val originalPaymentId: UUID?,
    val salesTransactionId: UUID,
    val status: String,
    val amount: BigDecimal,
    val paidAt: Instant,
    val reference: String?,
)
