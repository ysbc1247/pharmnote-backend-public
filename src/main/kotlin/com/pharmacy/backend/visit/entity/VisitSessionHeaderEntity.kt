package com.pharmacy.backend.visit.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import jakarta.persistence.Transient
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "visit_session_header")
class VisitSessionHeaderEntity(
    @Id
    @Column(name = "visit_session_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "owner_user_id", nullable = false)
    val salesRepUserId: UUID,

    @Transient
    val visitScheduleId: UUID?,

    @Column(name = "status_code", nullable = false)
    var status: String,

    @Formula("created_at")
    val startedAt: Instant,

    @Formula("updated_at")
    var lastSavedAt: Instant,

    @Column(name = "completed_at")
    var finalizedAt: Instant?,

    @Column(name = "vehicle_checked_at")
    var vehicleCheckedAt: Instant?,

    @Column(name = "preparation_confirmed_at")
    var preparationConfirmedAt: Instant?,

    @Column(name = "client_confirmed_at")
    var clientConfirmedAt: Instant?,

    @Transient
    var clientConfirmationMethod: String?,

    @Column(name = "client_signature_url")
    var signatureStorageKey: String?,

    @Column(name = "signed_payload_hash")
    var signatureSha256: String?,

    @Column(name = "restock_completed_at")
    var restockCompletedAt: Instant?,

    @Transient
    var restockCompletedByUserId: UUID?,

    @Column(name = "total_restock_amount", nullable = false)
    var saleAmount: BigDecimal,

    @Column(name = "total_return_amount", nullable = false)
    var returnAmount: BigDecimal,

    @Transient
    var sampleAmount: BigDecimal,

    @Column(name = "actual_payment_amount", nullable = false)
    var paymentAmount: BigDecimal,

    @Column(name = "closing_balance_amount", nullable = false)
    var receivableBalanceAfter: BigDecimal?,

    @Column(name = "completion_idempotency_key")
    var finalizationIdempotencyKey: String?,

    @Column(name = "memo")
    var note: String?,

    @Transient
    val idempotencyKey: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "draft_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "visit_operation_type", nullable = false)
    var visitOperationType: String = "sale",

    @Column(name = "previous_receivable_amount", nullable = false)
    var previousReceivableAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "net_sales_amount", nullable = false)
    var netSalesAmount: BigDecimal = saleAmount.subtract(returnAmount),

    @Column(name = "receivable_before_payment_amount", nullable = false)
    var receivableBeforePaymentAmount: BigDecimal = previousReceivableAmount.add(netSalesAmount),

    @Column(name = "suggested_payment_amount")
    var suggestedPaymentAmount: BigDecimal? = null,

    @Column(name = "payment_suggestion_source")
    var paymentSuggestionSource: String? = null,

    @Column(name = "suggestion_policy_id")
    var suggestionPolicyId: UUID? = null,

    @Column(name = "suggestion_policy_scope")
    var suggestionPolicyScope: String? = null,

    @Column(name = "suggestion_policy_version")
    var suggestionPolicyVersion: Int? = null,

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "suggestion_priority_snapshot", columnDefinition = "jsonb")
    var suggestionPrioritySnapshot: List<String>? = null,

    @Column(name = "closing_balance_type", nullable = false)
    var closingBalanceType: String = when {
        (receivableBalanceAfter ?: BigDecimal.ZERO) > BigDecimal.ZERO -> "receivable"
        (receivableBalanceAfter ?: BigDecimal.ZERO) < BigDecimal.ZERO -> "credit"
        else -> "settled"
    },

    @Column(name = "signer_name")
    var signerName: String? = null,

    @Column(name = "signature_status", nullable = false)
    var signatureStatus: String = if (clientConfirmedAt == null) "missing" else "captured",

    @Column(name = "signature_exception_reason")
    var signatureExceptionReason: String? = null,

    @Column(name = "cancelled_at")
    var cancelledAt: Instant? = null,

    @Column(name = "share_status", nullable = false)
    var shareStatus: String = "not_requested",

    @Column(name = "share_attempt_count", nullable = false)
    var shareAttemptCount: Int = 0,

    @Column(name = "last_share_error_code")
    var lastShareErrorCode: String? = null,

    @Column(name = "last_shared_at")
    var lastSharedAt: Instant? = null,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID = salesRepUserId,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID = salesRepUserId,
) {
    @PrePersist
    @PreUpdate
    fun synchronizeCanonicalSettlement() {
        netSalesAmount = saleAmount.subtract(returnAmount)
        receivableBeforePaymentAmount = previousReceivableAmount.add(netSalesAmount)
        if (receivableBalanceAfter == null) {
            receivableBalanceAfter = receivableBeforePaymentAmount.subtract(paymentAmount)
        }
        closingBalanceType = when {
            receivableBalanceAfter!! > BigDecimal.ZERO -> "receivable"
            receivableBalanceAfter!! < BigDecimal.ZERO -> "credit"
            else -> "settled"
        }
        signatureStatus = when {
            signatureExceptionReason != null -> "exception"
            clientConfirmedAt != null && signatureStorageKey != null -> "captured"
            else -> "missing"
        }
    }
}
