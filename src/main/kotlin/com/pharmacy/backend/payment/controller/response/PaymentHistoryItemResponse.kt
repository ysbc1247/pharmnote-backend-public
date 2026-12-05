package com.pharmacy.backend.payment.controller.response

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PaymentHistoryItemResponse(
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
) {
    companion object {
        fun from(dto: com.pharmacy.backend.payment.dto.PaymentHistoryItemDto) = PaymentHistoryItemResponse(
            dto.paymentId, dto.accountId, dto.accountName, dto.paidAt, dto.paymentMethod,
            dto.amount, dto.signedAmount, dto.status, dto.originalPaymentId, dto.salesTransactionId,
            dto.sourceChannel, dto.sourceType, dto.reference, dto.balanceAfter,
        )
    }
}
