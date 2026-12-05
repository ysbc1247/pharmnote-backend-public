package com.pharmacy.backend.courier.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "courier_shipment_header")
class CourierShipmentHeaderEntity(
    @Id
    @Column(name = "courier_shipment_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "courier_request_id", nullable = false)
    val courierRequestId: UUID,

    @Column(name = "supplier_id")
    val supplierId: UUID?,

    @Column(name = "shipped_by_user_id", nullable = false)
    val processedByUserId: UUID,

    @Column(name = "completion_result", nullable = false)
    val status: String,

    @Column(name = "shipped_at", nullable = false)
    val completedAt: Instant,

    @Column(name = "courier_shipment_no", nullable = false)
    val supplierStatementNumber: String,

    @Transient
    val note: String?,

    @Column(name = "fulfillment_source_type", nullable = false)
    val fulfillmentSourceType: String,

    @Column(name = "source_stock_location_id")
    val sourceStockLocationId: UUID?,

    @Column(name = "idempotency_key", nullable = false)
    val idempotencyKey: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "statement_printed_at")
    var statementPrintedAt: Instant? = null,

    @Formula("0")
    var entityVersion: Long,
)
