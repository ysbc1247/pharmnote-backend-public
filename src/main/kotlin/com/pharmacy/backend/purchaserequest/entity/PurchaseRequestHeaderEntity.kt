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
@Table(name = "purchase_request_header")
class PurchaseRequestHeaderEntity(
    @Id
    @Column(name = "purchase_request_header_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "request_no", nullable = false)
    val requestNo: String,

    @Column(name = "revision_no", nullable = false)
    var revisionNo: Int,

    @Column(name = "supplier_id", nullable = false)
    val supplierId: UUID,

    @Column(name = "requester_user_id", nullable = false)
    val requesterUserId: UUID,

    @Column(name = "destination_stock_location_id", nullable = false)
    val destinationStockLocationId: UUID,

    @Column(name = "supplier_payable_account_id", nullable = false)
    val supplierPayableAccountId: UUID,

    @Column(nullable = false)
    var status: String,

    @Column(name = "requested_total_amount", nullable = false)
    var requestedTotalAmount: BigDecimal,

    @Column(name = "supplier_final_total_amount")
    var confirmedTotalAmount: BigDecimal?,

    @Column(name = "requested_total_base_quantity", nullable = false)
    var requestedTotalBaseQuantity: Int,

    @Column(name = "bonus_total_base_quantity", nullable = false)
    var bonusTotalBaseQuantity: Int,

    @Column(name = "submitted_at")
    var submittedAt: Instant?,

    @Column(name = "last_submitted_at")
    var lastSubmittedAt: Instant?,

    @Column(name = "supplier_opened_at")
    var supplierOpenedAt: Instant?,

    @Column(name = "returned_at")
    var returnedAt: Instant?,

    @Column(name = "return_reason_code")
    var returnReasonCode: String?,

    @Column(name = "return_memo")
    var returnMemo: String?,

    @Column(name = "completed_at")
    var completedAt: Instant?,

    @Column(name = "completed_by_supplier_user_id")
    var completedBySupplierUserId: UUID?,

    @Column(name = "posted_purchase_transaction_id")
    var postedPurchaseTransactionId: UUID?,

    @Column(name = "final_trade_statement_id")
    var finalPurchaseStatementId: UUID?,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "row_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "requested_gross_purchase_amount", nullable = false)
    var requestedGrossPurchaseAmount: BigDecimal = requestedTotalAmount,

    @Column(name = "requested_return_amount", nullable = false)
    var requestedReturnAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "supplier_final_gross_purchase_amount")
    var supplierFinalGrossPurchaseAmount: BigDecimal? = null,

    @Column(name = "supplier_final_return_amount")
    var supplierFinalReturnAmount: BigDecimal? = null,

    @Column(name = "requested_return_base_quantity", nullable = false)
    var requestedReturnBaseQuantity: Int = 0,
)
