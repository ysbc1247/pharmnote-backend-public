package com.pharmacy.backend.visit.dto

import java.util.UUID
import java.math.BigDecimal
import java.time.Instant

data class VisitHistoryTransactionDto(
    val id: UUID,
    val number: String,
    val originalTransactionId: UUID?,
    val status: String,
    val transactionType: String,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val netSalesAmount: BigDecimal,
    val postedAt: Instant?,
    val reason: String?,
    val lines: List<VisitHistoryTransactionLineDto>,
    val inventoryEvidence: String,
    val movements: List<VisitHistoryMovementDto>,
)
