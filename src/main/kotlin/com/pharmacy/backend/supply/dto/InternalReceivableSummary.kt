package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableSummary(
    val currentBalance: BigDecimal,
    val positiveOwnerCount: Long,
    val openingBalance: BigDecimal,
    val increaseAmount: BigDecimal,
    val cancellationAmount: BigDecimal,
    val closingBalance: BigDecimal,
)
