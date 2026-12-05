package com.pharmacy.backend.sales.dto

import java.math.BigDecimal
import java.util.UUID

data class SalesTransactionDetailDto(
    val id: UUID,
    val productVariantId: UUID,
    val lineType: String,
    val quantity: Int,
    val unitPriceSnapshot: BigDecimal,
    val amount: BigDecimal,
    val unitCostSnapshot: BigDecimal,
    val dispatchUnitPriceSnapshot: BigDecimal,
    val costAmount: BigDecimal,
    val originalSalesTransactionDetailId: UUID? = null,
    val remainingReturnQuantity: Int? = null,
    val repMarginAmount: BigDecimal = amount.subtract(dispatchUnitPriceSnapshot.multiply(quantity.toBigDecimal())),
)
