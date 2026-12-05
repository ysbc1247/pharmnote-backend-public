package com.pharmacy.backend.payment.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PaymentDto(
    val id: UUID,
    val accountId: UUID,
    val salesTransactionId: UUID?,
    val receivedByUserId: UUID,
    val originalPaymentId: UUID?,
    val paymentMethod: String,
    val amount: BigDecimal,
    val status: String,
    val paidAt: Instant,
    val reference: String?,
    val idempotencyKey: String?,
    val balanceAfter: BigDecimal,
)
