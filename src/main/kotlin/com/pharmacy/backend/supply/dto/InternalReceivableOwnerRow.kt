package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableOwnerRow(
    val id: UUID,
    val responsibleUserId: UUID,
    val responsibleUserName: String?,
    val userStatus: String?,
    val currentBalance: BigDecimal,
    val openingBalance: BigDecimal,
    val increaseAmount: BigDecimal,
    val cancellationAmount: BigDecimal,
    val closingBalance: BigDecimal,
    val updatedAt: Instant,
)
