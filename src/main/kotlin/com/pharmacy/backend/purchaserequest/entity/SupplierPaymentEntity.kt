package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "supplier_payment")
class SupplierPaymentEntity(
    @Id
    @Column(name = "supplier_payment_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_payable_account_id", nullable = false)
    val supplierPayableAccountId: UUID,

    @Column(name = "supplier_id", nullable = false)
    val supplierId: UUID,

    @Column(name = "responsible_user_id", nullable = false)
    val responsibleUserId: UUID,

    @Column(name = "payment_no", nullable = false)
    val paymentNo: String,

    @Column(name = "payment_date", nullable = false)
    val paymentDate: LocalDate,

    @Column(name = "payment_amount", nullable = false)
    val paymentAmount: BigDecimal,

    @Column(name = "payment_method_code", nullable = false)
    val paymentMethodCode: String,

    @Column(name = "reference_text")
    val referenceText: String?,

    @Column(nullable = false)
    var status: String,

    @Column(name = "reversal_of_supplier_payment_id")
    val reversalOfSupplierPaymentId: UUID?,

    @Column(name = "idempotency_key", nullable = false)
    val idempotencyKey: String,

    @Column(name = "recorded_by_user_id", nullable = false)
    val recordedByUserId: UUID,

    @Column(name = "posted_at", nullable = false)
    val postedAt: Instant,

    @Column
    val memo: String?,

    @Column(name = "unapplied_amount_cache", nullable = false)
    var unappliedAmountCache: BigDecimal = paymentAmount,

    @Column(name = "application_version", nullable = false)
    var applicationVersion: Long = 0,
)
