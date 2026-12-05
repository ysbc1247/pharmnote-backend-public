package com.pharmacy.backend.order.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "order_request_execution")
class OrderRequestExecutionEntity(
    @Id @Column(name = "order_execution_id") val id: UUID,
    @Column(name = "tenant_id", nullable = false) val tenantId: UUID,
    @Column(name = "order_request_id", nullable = false) val orderRequestId: UUID,
    @Column(name = "courier_request_detail_id") val courierRequestDetailId: UUID?,
    @Column(name = "sales_transaction_detail_id") var salesTransactionDetailId: UUID?,
    @Column(nullable = false) var quantity: Int,
    @Column(name = "execution_status", nullable = false) var status: String,
    @Column(name = "created_at", nullable = false) val createdAt: Instant,
    @Column(name = "updated_at", nullable = false) var updatedAt: Instant,
)
