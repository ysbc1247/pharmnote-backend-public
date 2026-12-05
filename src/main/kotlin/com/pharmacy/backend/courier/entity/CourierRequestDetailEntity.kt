package com.pharmacy.backend.courier.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "courier_request_detail")
class CourierRequestDetailEntity(
    @Id
    @Column(name = "courier_request_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "courier_request_id", nullable = false)
    val courierRequestId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "supplier_product_id")
    val supplierProductMappingId: UUID?,

    @Column(name = "requested_quantity", nullable = false)
    val requestedQuantity: Int,

    @Column(name = "actual_shipped_quantity", nullable = false)
    var shippedQuantity: Int,

    @Column(name = "shortage_quantity", nullable = false)
    var shortageQuantity: Int,

    @Column(name = "actual_sale_price_snapshot", nullable = false)
    val saleUnitPriceSnapshot: BigDecimal,

    @Transient
    var purchaseUnitPriceSnapshot: BigDecimal?,

    @Column(name = "fulfillment_status", nullable = false)
    var status: String,

    @Column(name = "recommended_sale_price", nullable = false)
    var recommendedSalePrice: BigDecimal,

    @Column(name = "recommended_price_source_type", nullable = false)
    var recommendedPriceSourceType: String,

    @Column(name = "recommended_price_source_id")
    var recommendedPriceSourceId: UUID?,

    @Column(name = "price_change_reason", length = 500)
    var priceChangeReason: String?,

    @Column(name = "recommended_price_reference_date")
    var recommendedPriceReferenceDate: java.time.LocalDate? = null,

    @Column(name = "price_overridden_by_user_id")
    var priceOverriddenByUserId: UUID? = null,

    @Column(name = "price_overridden_at")
    var priceOverriddenAt: Instant? = null,

    @Column(name = "active", nullable = false)
    var active: Boolean,

    @Column(name = "source_order_request_id")
    val sourceOrderRequestId: UUID? = null,

    @Column(name = "request_line_memo")
    var requestLineMemo: String? = null,

    @Column(name = "supplier_line_memo")
    var supplierLineMemo: String? = null,

    @Column(name = "last_sale_date")
    var lastSaleDate: java.time.LocalDate? = null,

    @Column(name = "resolved_at")
    var resolvedAt: Instant? = null,

    @Column(name = "resolved_by_user_id")
    var resolvedByUserId: UUID? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,
)
