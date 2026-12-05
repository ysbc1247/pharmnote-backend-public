package com.pharmacy.backend.inventory.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "stock_balance")
class StockBalanceEntity(
    @Id
    @Column(name = "stock_balance_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "stock_location_id", nullable = false)
    val stockLocationId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(nullable = false)
    var quantity: Int,

    @Formula("average_company_cost")
    var averageUnitCost: BigDecimal,

    @Column(name = "average_company_cost", nullable = false)
    var averageCompanyCost: BigDecimal = averageUnitCost,

    @Column(name = "average_internal_supply_cost", nullable = false)
    var averageInternalSupplyCost: BigDecimal = averageUnitCost,

    @Formula("last_updated_at")
    var lastMovementAt: Instant?,

    @Column(name = "last_updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "balance_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "last_inventory_movement_id")
    var lastInventoryMovementId: UUID? = null,
)
