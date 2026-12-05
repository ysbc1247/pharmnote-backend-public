package com.pharmacy.backend.purchase.controller.request

import jakarta.validation.constraints.Min
import java.util.UUID

data class PurchaseLineRequest(
    val supplierProductMappingId: UUID,
    val productVariantId: UUID,
    val packUnitId: UUID?,
    val packCount: Int?,
    val purchasedBaseQuantity: Int?,

    val bonusPackUnitId: UUID?,

    @field:Min(value = 1, message = "{validation.quantity.positive}")
    val bonusPackCount: Int?,
)
