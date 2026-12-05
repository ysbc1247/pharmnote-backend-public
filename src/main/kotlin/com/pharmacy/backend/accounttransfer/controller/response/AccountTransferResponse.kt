package com.pharmacy.backend.accounttransfer.controller.response

import com.pharmacy.backend.accounttransfer.dto.AccountTransferDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class AccountTransferResponse(
    val id: UUID,
    val accountId: UUID,
    val fromOwnerUserId: UUID,
    val toOwnerUserId: UUID,
    val receivableBalanceSnapshot: BigDecimal,
    val reason: String?,
    val transferredAt: Instant,
    val transferredByUserId: UUID,
    val idempotencyKey: String,
) {
    companion object {
        fun from(dto: AccountTransferDto): AccountTransferResponse =
            AccountTransferResponse(
                id = dto.id,
                accountId = dto.accountId,
                fromOwnerUserId = dto.fromOwnerUserId,
                toOwnerUserId = dto.toOwnerUserId,
                receivableBalanceSnapshot = dto.receivableBalanceSnapshot,
                reason = dto.reason,
                transferredAt = dto.transferredAt,
                transferredByUserId = dto.transferredByUserId,
                idempotencyKey = dto.idempotencyKey,
            )
    }
}
