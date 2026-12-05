package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.util.UUID

data class InternalSupplyDetailDto(
    val id: UUID,
    val productVariantId: UUID,
    val productId: UUID?,
    val productCode: String?,
    val productName: String?,
    val productNameAbbr: String?,
    val variantName: String?,
    val specification: String?,
    val unitCode: String?,
    val quantity: Int,
    val unitCostSnapshot: BigDecimal,
    val dispatchUnitPriceSnapshot: BigDecimal,
    val suggestedDispatchUnitPriceSnapshot: BigDecimal,
    val dispatchPriceChangeReasonCode: String?,
    val dispatchPriceChangeReasonDetail: String?,
    val amount: BigDecimal,
    val sourceInventoryMovementId: UUID?,
    val destinationInventoryMovementId: UUID?,
)
