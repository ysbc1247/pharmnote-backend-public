package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "supplier_payment_application")
class SupplierPaymentApplicationEntity(
    @Id
    @Column(name = "supplier_payment_application_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_payable_account_id", nullable = false)
    val supplierPayableAccountId: UUID,

    @Column(name = "application_batch_id", nullable = false)
    val applicationBatchId: UUID,

    @Column(name = "supplier_payment_id", nullable = false)
    val supplierPaymentId: UUID,

    @Column(name = "target_supplier_payable_ledger_id", nullable = false)
    val targetSupplierPayableLedgerId: UUID,

    @Column(name = "source_selection_sequence_no", nullable = false)
    val sourceSelectionSequenceNo: Int,

    @Column(name = "target_selection_sequence_no", nullable = false)
    val targetSelectionSequenceNo: Int,

    @Column(name = "applied_amount", nullable = false)
    val appliedAmount: BigDecimal,

    @Column(name = "application_type", nullable = false)
    val applicationType: String,

    @Column(name = "reversal_of_application_id")
    val reversalOfApplicationId: UUID?,

    @Column(name = "idempotency_key", nullable = false)
    val idempotencyKey: String,

    @Column(name = "applied_by_user_id", nullable = false)
    val appliedByUserId: UUID,

    @Column(name = "applied_at", nullable = false)
    val appliedAt: Instant,
)
