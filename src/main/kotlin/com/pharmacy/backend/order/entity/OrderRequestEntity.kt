package com.pharmacy.backend.order.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "restock_backorder")
class OrderRequestEntity(
    @Id
    @Column(name = "order_request_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "owner_user_id", nullable = false)
    var currentOwnerUserId: UUID,

    @Formula("(SELECT detail.visit_session_id FROM visit_session_detail detail WHERE detail.visit_session_detail_id = source_visit_session_detail_id)")
    val visitSessionId: UUID?,

    @Column(name = "source_visit_session_detail_id", nullable = false)
    val visitSessionDetailId: UUID?,

    @Transient
    val courierRequestDetailId: UUID?,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "requested_quantity", nullable = false)
    val requestedQuantity: Int,

    @Column(name = "fulfilled_quantity", nullable = false)
    var fulfilledQuantity: Int,

    @Column(name = "follow_up_method", nullable = false)
    var fulfillmentMethod: String,

    @Column(nullable = false)
    var status: String,

    @Formula("created_at")
    val requestedAt: Instant,

    @Column(name = "planned_at")
    var resolvedAt: Instant?,

    @Column(name = "memo")
    var note: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,

    @Column(name = "remaining_quantity", nullable = false)
    var remainingQuantity: Int = requestedQuantity - fulfilledQuantity,

    @Column(name = "courier_request_id")
    var courierRequestId: UUID? = null,

    @Column(name = "courier_fulfilled_quantity", nullable = false)
    var courierFulfilledQuantity: Int = 0,

    @Column(name = "fulfilled_sales_transaction_detail_id")
    var fulfilledSalesTransactionDetailId: UUID? = null,
)
