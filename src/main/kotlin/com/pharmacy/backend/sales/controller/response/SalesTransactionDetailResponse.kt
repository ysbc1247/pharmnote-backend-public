package com.pharmacy.backend.sales.controller.response

import com.pharmacy.backend.sales.dto.SalesTransactionDetailDto
import java.math.BigDecimal
import java.util.UUID

data class SalesTransactionDetailResponse(
    val id: UUID,
    val productVariantId: UUID,
    val lineType: String,
    val quantity: Int,
    val unitPriceSnapshot: BigDecimal,
    val amount: BigDecimal,
    val unitCostSnapshot: BigDecimal?,
    val costAmount: BigDecimal?,
    val dispatchUnitPriceSnapshot: BigDecimal,
    val salesRepProfit: BigDecimal,
    val originalSalesTransactionDetailId: UUID?,
    val remainingReturnQuantity: Int?,
) {
    companion object {
        fun from(
            dto: SalesTransactionDetailDto,
            includeCompanyCost: Boolean,
        ): SalesTransactionDetailResponse =
            SalesTransactionDetailResponse(
                id = dto.id,
                productVariantId = dto.productVariantId,
                lineType = dto.lineType,
                quantity = dto.quantity,
                unitPriceSnapshot = dto.unitPriceSnapshot,
                amount = dto.amount,
                unitCostSnapshot = dto.unitCostSnapshot.takeIf { includeCompanyCost },
                costAmount = dto.costAmount.takeIf { includeCompanyCost },
                dispatchUnitPriceSnapshot = dto.dispatchUnitPriceSnapshot,
                salesRepProfit = dto.repMarginAmount,
                originalSalesTransactionDetailId = dto.originalSalesTransactionDetailId,
                remainingReturnQuantity = dto.remainingReturnQuantity,
            )
    }
}
