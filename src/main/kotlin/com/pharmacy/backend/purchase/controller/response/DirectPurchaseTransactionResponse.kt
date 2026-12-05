package com.pharmacy.backend.purchase.controller.response

import com.pharmacy.backend.purchase.dto.PurchaseTransactionDetailDto
import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class DirectPurchaseTransactionResponse(
    val id: UUID,
    val supplierId: UUID,
    val stockLocationId: UUID?,
    val purchaserUserId: UUID,
    val status: String,
    val purchaseType: String,
    val transactionDate: LocalDate,
    val totalAmount: BigDecimal,
    val postedAt: Instant?,
    val note: String?,
    val purchaseTransactionNo: String,
    val grossPurchaseAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val calculatedPurchaseAmount: BigDecimal,
    val details: List<DirectPurchaseLineResponse>,
) {
    companion object {
        fun from(dto: PurchaseTransactionDto) = DirectPurchaseTransactionResponse(
            id = dto.id,
            supplierId = dto.supplierId,
            stockLocationId = dto.stockLocationId,
            purchaserUserId = dto.purchaserUserId,
            status = dto.status,
            purchaseType = dto.purchaseType,
            transactionDate = dto.transactionDate,
            totalAmount = dto.totalAmount,
            postedAt = dto.postedAt,
            note = dto.note,
            purchaseTransactionNo = dto.purchaseTransactionNo,
            grossPurchaseAmount = dto.grossPurchaseAmount,
            returnAmount = dto.returnAmount,
            calculatedPurchaseAmount = dto.calculatedPurchaseAmount,
            details = dto.details.map(DirectPurchaseLineResponse::from),
        )
    }
}

data class DirectPurchaseLineResponse(
    val id: UUID,
    val productVariantId: UUID,
    val supplierProductMappingId: UUID,
    val packUnitId: UUID?,
    val packCount: Int?,
    val conversionQuantitySnapshot: Int,
    val purchasedBaseQuantity: Int,
    val totalReceivedBaseQuantity: Int,
    val purchaseBaseUnitPriceSnapshot: BigDecimal,
    val purchaseAmount: BigDecimal,
    val lineAction: String,
    val inventoryBaseQuantityDelta: Int,
    val signedPurchaseAmount: BigDecimal,
    val returnReasonCode: String?,
    val returnMemo: String?,
) {
    companion object {
        fun from(dto: PurchaseTransactionDetailDto) = DirectPurchaseLineResponse(
            id = dto.id,
            productVariantId = dto.productVariantId,
            supplierProductMappingId = dto.supplierProductMappingId,
            packUnitId = dto.packUnitId,
            packCount = dto.packCount,
            conversionQuantitySnapshot = dto.conversionQuantitySnapshot,
            purchasedBaseQuantity = dto.purchasedBaseQuantity,
            totalReceivedBaseQuantity = dto.totalReceivedBaseQuantity,
            purchaseBaseUnitPriceSnapshot = dto.purchaseBaseUnitPriceSnapshot,
            purchaseAmount = dto.purchaseAmount,
            lineAction = dto.lineAction,
            inventoryBaseQuantityDelta = dto.inventoryBaseQuantityDelta,
            signedPurchaseAmount = dto.signedPurchaseAmount,
            returnReasonCode = dto.returnReasonCode,
            returnMemo = dto.returnMemo,
        )
    }
}
