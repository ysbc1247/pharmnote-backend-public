package com.pharmacy.backend.payment.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PaymentHistoryItemDto(
    val paymentId: UUID,
    val accountId: UUID,
    val accountName: String,
    val paidAt: Instant,
    val paymentMethod: String,
    val amount: BigDecimal,
    val signedAmount: BigDecimal,
    val status: String,
    val originalPaymentId: UUID?,
    val salesTransactionId: UUID?,
    val sourceChannel: String?,
    val sourceType: String,
    val reference: String?,
    val balanceAfter: BigDecimal?,
)
