package com.pharmacy.backend.inventory.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "inventory_movement")
class InventoryMovementEntity(
    @Id
    @Column(name = "inventory_movement_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "stock_location_id", nullable = false)
    val stockLocationId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "movement_type", nullable = false)
    val movementType: String,

    @Column(name = "quantity_delta", nullable = false)
    val signedQuantity: Int,

    @Column(name = "company_cost_unit_snapshot", nullable = false)
    val unitCostSnapshot: BigDecimal,

    @Column(name = "internal_supply_cost_unit_snapshot", nullable = false)
    val internalSupplyUnitCostSnapshot: BigDecimal = unitCostSnapshot,

    @Column(name = "source_type", nullable = false)
    val sourceType: String,

    @Column(name = "source_id", nullable = false)
    val sourceId: UUID,

    @Column(name = "source_line_id")
    val sourceLineId: UUID?,

    @Column(name = "transfer_group_id")
    val transferGroupId: UUID? = null,

    @Column(name = "reversal_of_inventory_movement_id")
    val reversalOfInventoryMovementId: UUID? = null,

    @Column(name = "stock_quantity_before", nullable = false)
    val stockQuantityBefore: Int = 0,

    @Column(name = "stock_quantity_after", nullable = false)
    val stockQuantityAfter: Int = stockQuantityBefore + signedQuantity,

    @Column(name = "effective_business_date", nullable = false)
    val effectiveBusinessDate: java.time.LocalDate = java.time.LocalDate.ofEpochDay(0),

    @Column(name = "occurred_at", nullable = false)
    val occurredAt: Instant,

    @Column(name = "idempotency_key", nullable = false)
    val idempotencyKey: String,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID = sourceId,

    @Column(name = "memo")
    val memo: String? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
