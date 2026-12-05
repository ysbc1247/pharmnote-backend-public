package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "supplier_payable_account")
class SupplierPayableAccountEntity(
    @Id
    @Column(name = "supplier_payable_account_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_id")
    val supplierId: UUID?,

    @Column(name = "responsible_user_id", nullable = false)
    val responsibleUserId: UUID,

    @Column(name = "current_payable_amount_cache", nullable = false)
    var currentPayableAmountCache: BigDecimal,

    @Version
    @Column(name = "payable_version", nullable = false)
    var payableVersion: Long,

    @Column(nullable = false)
    var active: Boolean,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Column(name = "settlement_account_type", nullable = false)
    val settlementAccountType: String = "external_supplier_payable",
)
