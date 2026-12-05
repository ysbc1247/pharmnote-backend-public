package com.pharmacy.backend.purchase.controller.response

import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class PurchaseTransactionResponse(
    val id: UUID,
    val supplierId: UUID,
    val stockLocationId: UUID?,
    val courierShipmentId: UUID?,
    val originalTransactionId: UUID?,
    val purchaserUserId: UUID,
    val status: String,
    val purchaseType: String,
    val transactionDate: LocalDate,
    val totalAmount: BigDecimal,
    val postedAt: Instant?,
    val postedByUserId: UUID?,
    val idempotencyKey: String?,
    val note: String?,
    val purchaseTransactionNo: String,
    val purchaseRequestHeaderId: UUID?,
    val supplierPayableAccountId: UUID?,
    val grossPurchaseAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val calculatedPurchaseAmount: BigDecimal,
    val reversalTransactionId: UUID? = null,
    val reversalReason: String? = null,
    val reversedAt: Instant? = null,
    val reversedByUserId: UUID? = null,
    val details: List<PurchaseTransactionDetailResponse>,
) {
    companion object {
        fun from(dto: PurchaseTransactionDto): PurchaseTransactionResponse =
            PurchaseTransactionResponse(
                id = dto.id,
                reversalTransactionId = dto.reversalTransactionId,
                reversalReason = dto.reversalReason,
                reversedAt = dto.reversedAt,
                reversedByUserId = dto.reversedByUserId,
                supplierId = dto.supplierId,
                stockLocationId = dto.stockLocationId,
                courierShipmentId = dto.courierShipmentId,
                originalTransactionId = dto.originalTransactionId,
                purchaserUserId = dto.purchaserUserId,
                status = dto.status,
                purchaseType = dto.purchaseType,
                transactionDate = dto.transactionDate,
                totalAmount = dto.totalAmount,
                postedAt = dto.postedAt,
                postedByUserId = dto.postedByUserId,
                idempotencyKey = dto.idempotencyKey,
                note = dto.note,
                purchaseTransactionNo = dto.purchaseTransactionNo,
                purchaseRequestHeaderId = dto.purchaseRequestHeaderId,
                supplierPayableAccountId = dto.supplierPayableAccountId,
                grossPurchaseAmount = dto.grossPurchaseAmount,
                returnAmount = dto.returnAmount,
                calculatedPurchaseAmount = dto.calculatedPurchaseAmount,
                details = dto.details.map(PurchaseTransactionDetailResponse::from),
            )
    }
}
