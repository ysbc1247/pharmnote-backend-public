package com.pharmacy.backend.receivable.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "receivable_ledger")
class ReceivableLedgerEntity(
    @Id
    @Column(name = "receivable_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "owner_user_id", nullable = false)
    var currentOwnerUserId: UUID,

    @Formula("(CASE WHEN source_type = 'sales_transaction' THEN source_id END)")
    val salesTransactionId: UUID?,

    @Formula("(CASE WHEN source_type = 'payment' THEN source_id END)")
    val paymentId: UUID?,

    @Column(name = "ledger_group_id", nullable = false)
    val ledgerGroupId: UUID,

    @Column(name = "ledger_sequence_no", nullable = false)
    val ledgerSequenceNo: Int,

    @Column(name = "group_sequence_no", nullable = false)
    val groupSequenceNo: Int,

    @Column(name = "source_type", nullable = false)
    val sourceType: String,

    @Column(name = "source_id", nullable = false)
    val sourceId: UUID,

    @Column(name = "entry_type", nullable = false)
    val entryType: String,

    @Column(name = "amount_delta", nullable = false)
    val signedAmount: BigDecimal,

    @Column(name = "balance_after", nullable = false)
    val balanceAfter: BigDecimal,

    @Column(name = "balance_type", nullable = false)
    val balanceType: String,

    @Column(name = "effective_business_date", nullable = false)
    val effectiveBusinessDate: java.time.LocalDate,

    @Column(name = "occurred_at", nullable = false)
    val occurredAt: Instant,

    @Column(name = "idempotency_key", nullable = false)
    val idempotencyKey: String,

    @Column(name = "reversal_of_receivable_id")
    val reversalOfReceivableId: UUID? = null,

    @Column(name = "adjustment_reason_code")
    val adjustmentReasonCode: String? = null,

    @Column(name = "approved_by_user_id")
    val approvedByUserId: UUID? = null,

    @Column(name = "memo")
    val note: String?,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
