package com.pharmacy.backend.inventory.controller.response

import com.pharmacy.backend.inventory.dto.InventoryMovementDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class InventoryMovementResponse(
    val id: UUID,
    val stockLocationId: UUID,
    val stockLocationName: String?,
    val stockLocationType: String?,
    val productVariantId: UUID,
    val productVariantName: String?,
    val productVariantSku: String?,
    val movementType: String,
    val signedQuantity: Int,
    val unitCostSnapshot: BigDecimal?,
    val sourceType: String,
    val sourceId: UUID,
    val sourceLineId: UUID?,
    val occurredAt: Instant,
    val idempotencyKey: String,
) {
    companion object {
        fun from(dto: InventoryMovementDto, includeCost: Boolean = true): InventoryMovementResponse =
            InventoryMovementResponse(
                id = dto.id,
                stockLocationId = dto.stockLocationId,
                stockLocationName = dto.stockLocationName,
                stockLocationType = dto.stockLocationType,
                productVariantId = dto.productVariantId,
                productVariantName = dto.productVariantName,
                productVariantSku = dto.productVariantSku,
                movementType = dto.movementType,
                signedQuantity = dto.signedQuantity,
                unitCostSnapshot = dto.unitCostSnapshot.takeIf { includeCost },
                sourceType = dto.sourceType,
                sourceId = dto.sourceId,
                sourceLineId = dto.sourceLineId,
                occurredAt = dto.occurredAt,
                idempotencyKey = dto.idempotencyKey,
            )
    }
}
