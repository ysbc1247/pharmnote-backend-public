package com.pharmacy.backend.returninspection.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "return_inventory_item")
class ReturnInspectionEntity(
    @Id
    @Column(name = "return_inventory_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "return_sales_transaction_detail_id", nullable = false)
    val salesTransactionDetailId: UUID,

    @Column(name = "current_return_pending_location_id", nullable = false)
    val stockLocationId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "received_quantity", nullable = false)
    val quantity: Int,

    @Column(nullable = false)
    var status: String,

    @Column(name = "inspected_by_user_id")
    var inspectedByUserId: UUID?,

    @Column(name = "inspected_at")
    var inspectedAt: Instant?,

    @Column(name = "return_reason")
    var reason: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "processing_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "owner_user_id", nullable = false)
    val ownerUserId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "released_quantity", nullable = false)
    var releasedQuantity: Int = 0,

    @Column(name = "disposed_quantity", nullable = false)
    var disposedQuantity: Int = 0,

    @Column(name = "remaining_quantity", nullable = false)
    var remainingQuantity: Int = quantity,

    @Column(name = "return_unit_price", nullable = false)
    val returnUnitPrice: BigDecimal,

    @Column(name = "company_cost_unit_snapshot", nullable = false)
    val companyCostUnitSnapshot: BigDecimal,

    @Column(name = "internal_supply_cost_unit_snapshot")
    val internalSupplyCostUnitSnapshot: BigDecimal? = null,

    @Column(name = "last_processed_at")
    var lastProcessedAt: Instant? = null,

    @Column(name = "last_processed_by_user_id")
    var lastProcessedByUserId: UUID? = null,

    @Column(name = "last_disposal_reason")
    var lastDisposalReason: String? = null,

    @Column(name = "returned_at", nullable = false)
    val returnedAt: Instant = createdAt,

    @Column(name = "memo")
    var memo: String? = null,
)
