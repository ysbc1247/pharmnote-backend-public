package com.pharmacy.backend.purchase.dto

import java.math.BigDecimal
import java.util.UUID

data class PurchaseTransactionDetailDto(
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
    val dispatchUnitPriceSnapshot: BigDecimal?,
    val internalSupplyAmount: BigDecimal?,
    val effectiveInternalSupplyUnitCost: BigDecimal?,
    val carReceiptCompanyMarginAmount: BigDecimal?,
)
