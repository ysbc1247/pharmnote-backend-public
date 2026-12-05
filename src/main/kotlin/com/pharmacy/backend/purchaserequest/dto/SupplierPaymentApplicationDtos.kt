package com.pharmacy.backend.purchaserequest.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ApplySupplierPaymentCommandDto(
    val actor: ActorDto,
    val payableAccountId: UUID,
    val expectedPayableVersion: Long,
    val advancePaymentIdsInSelectionOrder: List<UUID>,
    val targetLedgerIdsInSelectionOrder: List<UUID>,
    val cashAmount: BigDecimal,
    val paymentMethodCode: String,
    val referenceText: String?,
    val memo: String?,
    val idempotencyKey: String,
    val paymentDate: LocalDate? = null,
)

data class SupplierPaymentApplicationResultDto(
    val applicationBatchId: UUID,
    val cashSupplierPaymentId: UUID?,
    val cashSupplierPaymentNo: String?,
    val appliedAmount: BigDecimal,
    val unappliedCashAmount: BigDecimal,
    val currentReceivableAmount: BigDecimal,
    val availableAdvanceAmount: BigDecimal,
    val applicationIds: List<UUID>,
)

data class SupplierPaymentApplicationDto(
    val id: UUID,
    val applicationBatchId: UUID,
    val supplierPaymentId: UUID,
    val targetSupplierPayableLedgerId: UUID,
    val sourceSelectionSequenceNo: Int,
    val targetSelectionSequenceNo: Int,
    val appliedAmount: BigDecimal,
    val applicationType: String,
    val reversalOfApplicationId: UUID?,
    val appliedAt: Instant,
)

data class SupplierPaymentDto(
    val id: UUID,
    val paymentNo: String,
    val paymentDate: LocalDate,
    val paymentAmount: BigDecimal,
    val unappliedAmount: BigDecimal,
    val paymentMethodCode: String,
    val referenceText: String?,
    val memo: String?,
    val status: String,
    val reversalOfSupplierPaymentId: UUID?,
    val recordedByUserId: UUID,
    val recordedByUserName: String?,
    val postedAt: Instant,
    val applications: List<SupplierPaymentApplicationDto>,
    val balanceBefore: BigDecimal? = null,
    val balanceAfter: BigDecimal? = null,
    val reversalSupplierPaymentId: UUID? = null,
    val reversedAt: Instant? = null,
    val reversedByUserId: UUID? = null,
    val reversedByUserName: String? = null,
    val reversalReason: String? = null,
    val reversalBalanceAfter: BigDecimal? = null,
)
