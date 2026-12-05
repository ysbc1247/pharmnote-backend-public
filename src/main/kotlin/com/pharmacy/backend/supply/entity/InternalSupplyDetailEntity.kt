package com.pharmacy.backend.supply.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "internal_supply_detail")
class InternalSupplyDetailEntity(
    @Id
    @Column(name = "internal_supply_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "internal_supply_id", nullable = false)
    val internalSupplyId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(nullable = false)
    val quantity: Int,

    @Column(name = "company_cost_unit_price_snapshot", nullable = false)
    var unitCostSnapshot: BigDecimal,

    @Column(name = "dispatch_unit_price_snapshot", nullable = false)
    var dispatchUnitPriceSnapshot: BigDecimal,

    @Column(name = "suggested_dispatch_unit_price_snapshot", nullable = false)
    val suggestedDispatchUnitPriceSnapshot: BigDecimal = dispatchUnitPriceSnapshot,

    @Column(name = "dispatch_price_change_reason_code")
    val dispatchPriceChangeReasonCode: String? = null,

    @Column(name = "dispatch_price_change_reason_detail")
    val dispatchPriceChangeReasonDetail: String? = null,

    @Column(name = "internal_supply_amount", nullable = false)
    var amount: BigDecimal,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "product_price_id", nullable = false)
    val productPriceId: UUID,

    @Column(name = "company_cost_amount", nullable = false)
    var companyCostAmount: BigDecimal = unitCostSnapshot.multiply(quantity.toBigDecimal()),

    @Column(name = "company_margin_amount", nullable = false)
    var companyMarginAmount: BigDecimal = amount.subtract(companyCostAmount),

    @Column(name = "source_inventory_movement_id")
    var sourceInventoryMovementId: UUID? = null,

    @Column(name = "destination_inventory_movement_id")
    var destinationInventoryMovementId: UUID? = null,
)
