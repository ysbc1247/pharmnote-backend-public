package com.pharmacy.backend.inventory.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class InventoryAdjustmentCommandDto(
    val actor: ActorDto,
    val stockLocationId: UUID,
    val productVariantId: UUID,
    val signedQuantity: Int,
    val unitCost: BigDecimal,
    val reason: String,
    val idempotencyKey: String,
)
