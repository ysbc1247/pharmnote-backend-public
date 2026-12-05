package com.pharmacy.backend.inventory.count.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class InventoryCountRequest(
    @field:NotBlank
    val operationType: String,
    @field:Size(min = 8, max = 100)
    val idempotencyKey: String,
    @field:Size(min = 1, max = 100)
    @field:Valid
    val confirmedLines: List<InventoryCountLineRequest>,
    @field:Size(max = 500)
    val note: String?,
)

data class InventoryCountLineRequest(
    val productVariantId: UUID,
    @field:Min(0)
    val countedQuantity: Int,
    @field:Min(0)
    val stockVersion: Long,
    @field:DecimalMin("0.0000")
    val unitCostSnapshot: BigDecimal?,
)
