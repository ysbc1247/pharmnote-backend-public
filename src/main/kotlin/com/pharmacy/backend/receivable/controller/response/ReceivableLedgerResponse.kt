package com.pharmacy.backend.receivable.controller.response

import com.pharmacy.backend.receivable.dto.ReceivableLedgerDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class ReceivableLedgerResponse(
    val id: UUID,
    val accountId: UUID,
    val salesTransactionId: UUID?,
    val paymentId: UUID?,
    val entryType: String,
    val signedAmount: BigDecimal,
    val balanceAfter: BigDecimal,
    val occurredAt: Instant,
    val idempotencyKey: String,
    val note: String?,
) {
    companion object {
        fun from(dto: ReceivableLedgerDto): ReceivableLedgerResponse =
            ReceivableLedgerResponse(
                id = dto.id,
                accountId = dto.accountId,
                salesTransactionId = dto.salesTransactionId,
                paymentId = dto.paymentId,
                entryType = dto.entryType,
                signedAmount = dto.signedAmount,
                balanceAfter = dto.balanceAfter,
                occurredAt = dto.occurredAt,
                idempotencyKey = dto.idempotencyKey,
                note = dto.note,
            )
    }
}
