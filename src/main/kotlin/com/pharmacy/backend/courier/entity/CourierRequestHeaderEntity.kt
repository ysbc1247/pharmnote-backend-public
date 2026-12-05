package com.pharmacy.backend.courier.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.math.BigDecimal
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "courier_request_header")
class CourierRequestHeaderEntity(
    @Id
    @Column(name = "courier_request_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "requested_by_user_id", nullable = false)
    val salesRepUserId: UUID,

    @Column(name = "supplier_id")
    val supplierId: UUID?,

    @Column(name = "request_status", nullable = false)
    var status: String,

    @Column(name = "recipient_name", nullable = false)
    val recipientNameSnapshot: String,

    @Column(name = "recipient_phone", nullable = false)
    val phoneSnapshot: String,

    @Column(name = "delivery_address1", nullable = false)
    val addressLine1Snapshot: String,

    @Column(name = "delivery_address2")
    val addressLine2Snapshot: String?,

    @Column(name = "delivery_postal_code")
    val postalCodeSnapshot: String?,

    @Column(name = "courier_request_no", nullable = false)
    val courierRequestNo: String,

    @Column(name = "fulfillment_source_type", nullable = false)
    val fulfillmentSourceType: String,

    @Column(name = "fulfillment_stock_location_id")
    val fulfillmentStockLocationId: UUID?,

    @Column(name = "requested_at", nullable = false)
    val requestedAt: Instant,

    @Column(name = "completed_at")
    var completedAt: Instant?,

    @Column(name = "completion_result")
    var completionResult: String? = null,

    @Column(name = "completed_by_user_id")
    var completedByUserId: UUID? = null,

    @Column(name = "source_order_request_id")
    val sourceOrderRequestId: UUID? = null,

    @Column(name = "memo")
    var note: String?,

    @Column(name = "idempotency_key", nullable = false, length = 100)
    val idempotencyKey: String,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,
    @Column(name = "goods_settlement_amount")
    var goodsSettlementAmount: BigDecimal? = null,

    @Column(name = "shipping_fee")
    var shippingFee: BigDecimal? = null,

    @Column(name = "representative_settlement_total")
    var representativeSettlementTotal: BigDecimal? = null,

    @Column(name = "representative_balance_after")
    var representativeBalanceAfter: BigDecimal? = null,

    @Column(name = "shipping_fee_confirmed_at")
    var shippingFeeConfirmedAt: Instant? = null,

    @Column(name = "shipping_fee_confirmed_by_user_id")
    var shippingFeeConfirmedByUserId: UUID? = null,

) {
    val shippingFeeConfirmed: Boolean get() = shippingFeeConfirmedAt != null
}
