package com.pharmacy.backend.sales.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.ColumnTransformer
import org.hibernate.annotations.Formula

@Entity
@Table(name = "sales_transaction_header")
class SalesTransactionHeaderEntity(
    @Id
    @Column(name = "sales_transaction_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    var accountId: UUID,

    @Column(name = "owner_user_id", nullable = false)
    var salesRepUserId: UUID,

    @Column(name = "source_visit_session_id")
    val visitSessionId: UUID?,

    @Column(name = "source_courier_shipment_id")
    val courierShipmentId: UUID?,

    @Column(name = "reversal_of_sales_transaction_id")
    val originalTransactionId: UUID?,

    @Column(name = "sales_transaction_type", nullable = false)
    var transactionType: String,

    @Column(nullable = false)
    var status: String,

    @Column(name = "sales_transaction_date", nullable = false)
    @ColumnTransformer(read = "sales_transaction_date::timestamp AT TIME ZONE 'UTC'", write = "(? AT TIME ZONE 'UTC')::date")
    var transactionAt: Instant,

    @Column(name = "gross_sale_amount", nullable = false)
    var subtotalAmount: BigDecimal,

    @Column(name = "return_amount", nullable = false)
    var discountAmount: BigDecimal,

    @Column(name = "net_sales_amount", nullable = false)
    var totalAmount: BigDecimal,

    @Transient
    val signatureStorageKey: String?,

    @Transient
    val signatureSha256: String?,

    @Column(name = "posted_at")
    var postedAt: Instant?,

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

    @Column(name = "sales_transaction_no", nullable = false)
    val salesTransactionNo: String = "SAL-${id.toString().replace("-", "").take(12).uppercase()}",

    @Column(name = "sales_channel", nullable = false)
    val salesChannel: String = when {
        visitSessionId != null -> "visit"
        courierShipmentId != null -> "courier"
        else -> "manual"
    },

    @Column(name = "inventory_source_stock_location_id")
    var inventorySourceStockLocationId: UUID? = null,

    @Column(name = "delivery_memo")
    val deliveryMemo: String? = null,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID = salesRepUserId,

    @Column(name = "manual_entry_reason")
    var manualEntryReason: String? = null,

    @Column(name = "posted_by_user_id")
    var postedByUserId: UUID? = salesRepUserId,
)
