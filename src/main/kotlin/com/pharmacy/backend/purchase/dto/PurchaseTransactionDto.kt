package com.pharmacy.backend.purchase.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class PurchaseTransactionDto(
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
    val details: List<PurchaseTransactionDetailDto> = emptyList(),
)
