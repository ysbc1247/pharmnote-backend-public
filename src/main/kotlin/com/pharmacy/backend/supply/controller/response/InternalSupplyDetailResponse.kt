package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalSupplyDetailDto
import java.math.BigDecimal
import java.util.UUID

data class InternalSupplyDetailResponse(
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
    val unitCostSnapshot: BigDecimal?,
    val dispatchUnitPriceSnapshot: BigDecimal,
    val suggestedDispatchUnitPriceSnapshot: BigDecimal,
    val dispatchPriceChangeReasonCode: String?,
    val dispatchPriceChangeReasonDetail: String?,
    val amount: BigDecimal,
    val sourceInventoryMovementId: UUID?,
    val destinationInventoryMovementId: UUID?,
) {
    companion object {
        fun from(
            dto: InternalSupplyDetailDto,
            includeCompanyCost: Boolean,
        ): InternalSupplyDetailResponse =
            InternalSupplyDetailResponse(
                id = dto.id,
                productVariantId = dto.productVariantId,
                productId = dto.productId,
                productCode = dto.productCode,
                productName = dto.productName,
                productNameAbbr = dto.productNameAbbr,
                variantName = dto.variantName,
                specification = dto.specification,
                unitCode = dto.unitCode,
                quantity = dto.quantity,
                unitCostSnapshot = dto.unitCostSnapshot.takeIf { includeCompanyCost },
                dispatchUnitPriceSnapshot = dto.dispatchUnitPriceSnapshot,
                suggestedDispatchUnitPriceSnapshot = dto.suggestedDispatchUnitPriceSnapshot,
                dispatchPriceChangeReasonCode = dto.dispatchPriceChangeReasonCode,
                dispatchPriceChangeReasonDetail = dto.dispatchPriceChangeReasonDetail,
                amount = dto.amount,
                sourceInventoryMovementId = dto.sourceInventoryMovementId,
                destinationInventoryMovementId = dto.destinationInventoryMovementId,
            )
    }
}
