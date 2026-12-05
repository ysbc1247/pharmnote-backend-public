package com.pharmacy.backend.purchaserequest.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ReverseSupplierPaymentCommandDto(
    val actor: ActorDto,
    val payableAccountId: UUID,
    val supplierPaymentId: UUID,
    val expectedPayableVersion: Long,
    val reason: String,
    val idempotencyKey: String,
)

data class SupplierPaymentReversalResultDto(
    val originalSupplierPaymentId: UUID,
    val reversalSupplierPaymentId: UUID,
    val reversalLedgerId: UUID,
    val reversedAmount: BigDecimal,
    val effectiveBusinessDate: LocalDate,
    val reversedAt: Instant,
    val reversedByUserId: UUID,
    val reason: String,
    val balanceBefore: BigDecimal,
    val balanceAfter: BigDecimal,
    val currentReceivableAmount: BigDecimal,
    val availableAdvanceAmount: BigDecimal,
)
