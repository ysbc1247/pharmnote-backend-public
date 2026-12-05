package com.pharmacy.backend.purchase.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "purchase_transaction_header")
class PurchaseTransactionHeaderEntity(
    @Id
    @Column(name = "purchase_transaction_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_id", nullable = false)
    val supplierId: UUID,

    @Column(name = "destination_stock_location_id")
    val stockLocationId: UUID?,

    @Column(name = "courier_shipment_id")
    val courierShipmentId: UUID?,

    @Column(name = "reversal_of_purchase_transaction_id")
    val originalTransactionId: UUID?,

    @Column(name = "purchaser_user_id", nullable = false)
    val purchaserUserId: UUID,

    @Column(nullable = false)
    var status: String,

    @Column(name = "purchase_channel", nullable = false)
    val purchaseType: String,

    @Column(name = "purchase_date", nullable = false)
    val transactionDate: LocalDate,

    @Column(name = "total_purchase_amount", nullable = false)
    val totalAmount: BigDecimal,

    @Column(name = "posted_at")
    var postedAt: Instant?,

    @Column(name = "posted_by_user_id")
    var postedByUserId: UUID?,

    @Column(name = "idempotency_key")
    val idempotencyKey: String?,

    @Column(name = "memo")
    val note: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "row_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "purchase_request_header_id")
    val purchaseRequestHeaderId: UUID? = null,

    @Column(name = "supplier_payable_account_id")
    val supplierPayableAccountId: UUID? = null,

    @Column(name = "calculated_purchase_amount", nullable = false)
    val calculatedPurchaseAmount: BigDecimal = totalAmount,

    @Column(name = "purchase_supply_amount", nullable = false)
    val purchaseSupplyAmount: BigDecimal = totalAmount,

    @Column(name = "purchase_vat_amount", nullable = false)
    val purchaseVatAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "invoice_difference_amount", nullable = false)
    val invoiceDifferenceAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "invoice_adjustment_reason")
    val invoiceAdjustmentReason: String? = null,

    @Column(name = "confirmed_by_admin_user_id")
    val confirmedByAdminUserId: UUID? = null,

    @Column(name = "gross_purchase_amount", nullable = false)
    val grossPurchaseAmount: BigDecimal = totalAmount,

    @Column(name = "return_amount", nullable = false)
    val returnAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "purchase_transaction_no", nullable = false)
    val purchaseTransactionNo: String = "PUR-${id.toString().replace("-", "").take(12).uppercase()}",

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID = postedByUserId ?: purchaserUserId,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID = postedByUserId ?: purchaserUserId,
)
