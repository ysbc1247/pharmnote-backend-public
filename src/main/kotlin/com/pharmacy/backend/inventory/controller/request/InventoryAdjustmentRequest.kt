package com.pharmacy.backend.inventory.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class InventoryAdjustmentRequest(
    val stockLocationId: UUID,
    val productVariantId: UUID,
    val signedQuantity: Int,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val unitCost: BigDecimal,

    @field:NotBlank(message = "{validation.reason.required}")
    @field:Size(max = 500, message = "{validation.reason.size}")
    val reason: String,

    @field:NotBlank(message = "{validation.idempotencyKey.required}")
    @field:Size(max = 100, message = "{validation.idempotencyKey.size}")
    val idempotencyKey: String,
)
