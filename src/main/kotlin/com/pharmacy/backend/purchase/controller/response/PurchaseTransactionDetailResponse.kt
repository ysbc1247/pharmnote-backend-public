package com.pharmacy.backend.purchase.controller.response

import com.pharmacy.backend.purchase.dto.PurchaseTransactionDetailDto
import java.math.BigDecimal
import java.util.UUID

data class PurchaseTransactionDetailResponse(
    val id: UUID,
    val productVariantId: UUID,
    val supplierProductMappingId: UUID,
    val packUnitId: UUID?,
    val packCount: Int?,
    val conversionQuantitySnapshot: Int,
    val purchasedBaseQuantity: Int,
    val bonusBaseQuantity: Int,
    val bonusPackUnitId: UUID?,
    val bonusPackCount: Int?,
    val bonusConversionQuantitySnapshot: Int?,
    val totalReceivedBaseQuantity: Int,
    val purchaseBaseUnitPriceSnapshot: BigDecimal,
    val purchaseAmount: BigDecimal,
    val effectiveUnitCost: BigDecimal?,
    val lineAction: String,
    val inventoryBaseQuantityDelta: Int,
    val signedPurchaseAmount: BigDecimal,
    val returnReasonCode: String?,
    val returnMemo: String?,
) {
    companion object {
        fun from(dto: PurchaseTransactionDetailDto): PurchaseTransactionDetailResponse =
            PurchaseTransactionDetailResponse(
                id = dto.id,
                productVariantId = dto.productVariantId,
                supplierProductMappingId = dto.supplierProductMappingId,
                packUnitId = dto.packUnitId,
                packCount = dto.packCount,
                conversionQuantitySnapshot = dto.conversionQuantitySnapshot,
                purchasedBaseQuantity = dto.purchasedBaseQuantity,
                bonusBaseQuantity = dto.bonusBaseQuantity,
                bonusPackUnitId = dto.bonusPackUnitId,
                bonusPackCount = dto.bonusPackCount,
                bonusConversionQuantitySnapshot = dto.bonusConversionQuantitySnapshot,
                totalReceivedBaseQuantity = dto.totalReceivedBaseQuantity,
                purchaseBaseUnitPriceSnapshot = dto.purchaseBaseUnitPriceSnapshot,
                purchaseAmount = dto.purchaseAmount,
                effectiveUnitCost = dto.effectiveUnitCost,
                lineAction = dto.lineAction,
                inventoryBaseQuantityDelta = dto.inventoryBaseQuantityDelta,
                signedPurchaseAmount = dto.signedPurchaseAmount,
                returnReasonCode = dto.returnReasonCode,
                returnMemo = dto.returnMemo,
            )
    }
}
