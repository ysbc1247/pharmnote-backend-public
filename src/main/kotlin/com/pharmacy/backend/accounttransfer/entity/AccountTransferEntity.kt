package com.pharmacy.backend.accounttransfer.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.ColumnTransformer
import org.hibernate.annotations.Formula

@Entity
@Table(name = "account_transfer")
class AccountTransferEntity(
    @Id
    @Column(name = "account_transfer_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "from_user_id", nullable = false)
    val fromOwnerUserId: UUID,

    @Column(name = "to_user_id", nullable = false)
    val toOwnerUserId: UUID,

    @Column(name = "balance_at_transfer", nullable = false)
    val receivableBalanceSnapshot: BigDecimal,

    @Column(name = "transfer_reason", nullable = false)
    val reason: String?,

    @Column(name = "transfer_date", nullable = false)
    @ColumnTransformer(read = "transfer_date::timestamptz", write = "?::date")
    val transferredAt: Instant,

    @Column(name = "created_by_user_id", nullable = false)
    val transferredByUserId: UUID,

    @Formula("account_transfer_id::text")
    val idempotencyKey: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "transfer_type", nullable = false)
    val transferType: String = "full_transfer_with_balance",
)
