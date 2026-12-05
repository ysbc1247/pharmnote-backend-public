package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "trade_statement_print_log")
class PurchaseStatementPrintLogEntity(
    @Id
    @Column(name = "trade_statement_print_log_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "trade_statement_id", nullable = false)
    val purchaseStatementId: UUID,

    @Column(name = "copy_type_code", nullable = false)
    val copyType: String,

    @Column(name = "print_sequence_no", nullable = false)
    val printSequenceNo: Int,

    @Column(name = "output_format", nullable = false)
    val outputFormat: String,

    @Column(name = "printed_by_user_id", nullable = false)
    val printedByUserId: UUID,

    @Column(name = "printed_at", nullable = false)
    val printedAt: Instant,

    @Column(name = "print_reason")
    val printReason: String?,

    @Column(name = "payload_hash", nullable = false)
    val documentHash: String,
)
