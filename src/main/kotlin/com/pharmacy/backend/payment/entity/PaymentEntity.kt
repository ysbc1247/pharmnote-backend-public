package com.pharmacy.backend.payment.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "payment")
class PaymentEntity(
    @Id
    @Column(name = "payment_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "payment_group_id", nullable = false)
    val paymentGroupId: UUID,

    @Column(name = "is_primary", nullable = false)
    val primary: Boolean,

    @Column(name = "payment_kind", nullable = false)
    val paymentKind: String,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "owner_user_id", nullable = false)
    val ownerUserId: UUID,

    @Column(name = "sales_transaction_id")
    val salesTransactionId: UUID?,

    @Column(name = "collected_by_user_id", nullable = false)
    val receivedByUserId: UUID,

    @Column(name = "reversal_of_payment_id")
    val originalPaymentId: UUID?,

    @Column(name = "payment_method", nullable = false)
    val paymentMethod: String,

    @Column(name = "payment_amount", nullable = false)
    val amount: BigDecimal,

    @Column(nullable = false)
    var status: String,

    @Column(name = "paid_at", nullable = false)
    val paidAt: Instant,

    @Column(name = "payment_reference_no")
    val reference: String?,

    @Column(name = "idempotency_key")
    val idempotencyKey: String?,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
