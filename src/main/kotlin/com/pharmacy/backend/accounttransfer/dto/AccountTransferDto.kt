package com.pharmacy.backend.accounttransfer.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class AccountTransferDto(
    val id: UUID,
    val accountId: UUID,
    val fromOwnerUserId: UUID,
    val toOwnerUserId: UUID,
    val receivableBalanceSnapshot: BigDecimal,
    val reason: String?,
    val transferredAt: Instant,
    val transferredByUserId: UUID,
    val idempotencyKey: String,
)
