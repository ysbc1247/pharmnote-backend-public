package com.pharmacy.backend.payment.controller.response

import com.pharmacy.backend.payment.dto.PaymentDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class PaymentResponse(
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
) {
    companion object {
        fun from(dto: PaymentDto): PaymentResponse = PaymentResponse(
            id = dto.id,
            accountId = dto.accountId,
            salesTransactionId = dto.salesTransactionId,
            receivedByUserId = dto.receivedByUserId,
            originalPaymentId = dto.originalPaymentId,
            paymentMethod = dto.paymentMethod,
            amount = dto.amount,
            status = dto.status,
            paidAt = dto.paidAt,
            reference = dto.reference,
            idempotencyKey = dto.idempotencyKey,
            balanceAfter = dto.balanceAfter,
        )
    }
}
