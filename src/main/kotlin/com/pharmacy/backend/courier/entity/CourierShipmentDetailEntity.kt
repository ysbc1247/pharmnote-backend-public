package com.pharmacy.backend.courier.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "courier_shipment_detail")
class CourierShipmentDetailEntity(
    @Id
    @Column(name = "courier_shipment_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "courier_shipment_id", nullable = false)
    val courierShipmentId: UUID,

    @Column(name = "courier_request_detail_id", nullable = false)
    val courierRequestDetailId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Formula("(SELECT detail.supplier_product_id FROM courier_request_detail detail WHERE detail.courier_request_detail_id = courier_request_detail_id AND detail.tenant_id = tenant_id)")
    val supplierProductMappingId: UUID?,

    @Formula("(SELECT detail.requested_quantity FROM courier_request_detail detail WHERE detail.courier_request_detail_id = courier_request_detail_id AND detail.tenant_id = tenant_id)")
    val requestedQuantity: Int,

    @Column(name = "actual_shipped_quantity", nullable = false)
    val shippedQuantity: Int,

    @Formula("(SELECT detail.shortage_quantity FROM courier_request_detail detail WHERE detail.courier_request_detail_id = courier_request_detail_id AND detail.tenant_id = tenant_id)")
    val shortageQuantity: Int,

    @Formula("0")
    val purchaseUnitPriceSnapshot: BigDecimal,

    @Column(name = "sale_price_snapshot", nullable = false)
    val saleUnitPriceSnapshot: BigDecimal,

    @Formula("0")
    val purchaseAmount: BigDecimal,

    @Column(name = "line_sales_amount", nullable = false)
    val saleAmount: BigDecimal,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
