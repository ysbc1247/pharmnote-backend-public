package com.pharmacy.backend.inventory.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class InventoryMovementCommandDto(
    val tenantId: UUID,
    val stockLocationId: UUID,
    val productVariantId: UUID,
    val movementType: String,
    val signedQuantity: Int,
    val unitCostSnapshot: BigDecimal,
    val sourceType: String,
    val sourceId: UUID,
    val sourceLineId: UUID?,
    val occurredAt: Instant,
    val idempotencyKey: String,
    val internalSupplyUnitCostSnapshot: BigDecimal = unitCostSnapshot,
    val createdByUserId: UUID = sourceId,
    val memo: String? = null,
    val transferGroupId: UUID? = null,
    val reversalOfInventoryMovementId: UUID? = null,
    val allowNegativeStock: Boolean = false,
    val effectiveBusinessDate: java.time.LocalDate? = null,
)
