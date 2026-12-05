package com.pharmacy.backend.inventory.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class InventoryMovementDto(
    val id: UUID,
    val stockLocationId: UUID,
    val stockLocationName: String? = null,
    val stockLocationType: String? = null,
    val productVariantId: UUID,
    val productVariantName: String? = null,
    val productVariantSku: String? = null,
    val movementType: String,
    val signedQuantity: Int,
    val unitCostSnapshot: BigDecimal,
    val sourceType: String,
    val sourceId: UUID,
    val sourceLineId: UUID?,
    val transferGroupId: UUID? = null,
    val occurredAt: Instant,
    val idempotencyKey: String,
)
