package com.pharmacy.backend.supply.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "internal_supply_header")
class InternalSupplyHeaderEntity(
    @Id
    @Column(name = "internal_supply_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "source_stock_location_id", nullable = false)
    val fromStockLocationId: UUID,

    @Column(name = "destination_stock_location_id")
    val toStockLocationId: UUID?,

    @Column(name = "reversal_of_internal_supply_id")
    val originalTransactionId: UUID?,

    @Column(nullable = false)
    var status: String,

    @Column(name = "supply_date", nullable = false)
    var supplyDate: LocalDate,

    @Column(name = "total_supply_amount", nullable = false)
    var totalValue: BigDecimal,

    @Column(name = "posted_at")
    var postedAt: Instant?,

    @Column(name = "posted_by_user_id")
    var postedByUserId: UUID?,

    @Transient
    var receivedAt: Instant?,

    @Transient
    var receivedByUserId: UUID?,

    @Transient
    var receiptIdempotencyKey: String?,

    @Column(name = "idempotency_key")
    val idempotencyKey: String?,

    @Column(name = "memo")
    var note: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "row_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "internal_supply_no", nullable = false)
    val internalSupplyNo: String = "IS-${id.toString().replace("-", "").take(12).uppercase()}",

    @Column(name = "supply_channel", nullable = false)
    val supplyChannel: String = "vehicle_transfer",

    @Column(name = "source_courier_shipment_id")
    val sourceCourierShipmentId: UUID? = null,

    @Column(name = "sales_rep_user_id", nullable = false)
    val salesRepUserId: UUID = receivedByUserId ?: postedByUserId
        ?: error("salesRepUserId is required"),

    @Column(name = "destination_account_id")
    val destinationAccountId: UUID? = null,

    @Column(name = "release_mode_snapshot", nullable = false)
    val releaseModeSnapshot: String = "immediate",

    @Column(name = "revision_no", nullable = false)
    var revisionNo: Int = 1,

    @Column(name = "submitted_at")
    var submittedAt: Instant? = null,

    @Column(name = "review_started_at")
    var reviewStartedAt: Instant? = null,

    @Column(name = "reviewed_by_user_id")
    var reviewedByUserId: UUID? = null,

    @Column(name = "returned_at")
    var returnedAt: Instant? = null,

    @Column(name = "return_reason")
    var returnReason: String? = null,

    @Column(name = "negative_stock_confirmed", nullable = false)
    var negativeStockConfirmed: Boolean = false,

    @Column(name = "negative_stock_reason_code")
    var negativeStockReasonCode: String? = null,

    @Column(name = "negative_stock_reason_detail")
    var negativeStockReasonDetail: String? = null,

    @Column(name = "negative_stock_confirmed_by_user_id")
    var negativeStockConfirmedByUserId: UUID? = null,

    @Column(name = "negative_stock_confirmed_at")
    var negativeStockConfirmedAt: Instant? = null,

    @Column(name = "submit_idempotency_key")
    var submitIdempotencyKey: String? = null,

    @Column(name = "review_idempotency_key")
    var reviewIdempotencyKey: String? = null,

    @Column(name = "return_idempotency_key")
    var returnIdempotencyKey: String? = null,

    @Column(name = "post_idempotency_key")
    var postIdempotencyKey: String? = null,

    @Column(name = "final_trade_statement_id")
    var finalTradeStatementId: UUID? = null,

    @Column(name = "internal_receivable_ledger_id")
    var internalReceivableLedgerId: UUID? = null,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID = postedByUserId ?: salesRepUserId,
)
