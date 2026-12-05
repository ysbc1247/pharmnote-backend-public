package com.pharmacy.backend.purchase.dto

import java.util.UUID

data class PurchaseLineCommandDto(
    val supplierProductMappingId: UUID,
    val productVariantId: UUID,
    val packUnitId: UUID?,
    val packCount: Int?,
    val purchasedBaseQuantity: Int?,
    val bonusPackUnitId: UUID?,
    val bonusPackCount: Int?,
)
