package com.pharmacy.backend.sales.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class SalesTransactionDto(
    val id: UUID,
    val accountId: UUID,
    val salesRepUserId: UUID,
    val visitSessionId: UUID?,
    val courierShipmentId: UUID?,
    val originalTransactionId: UUID?,
    val transactionType: String,
    val status: String,
    val transactionAt: Instant,
    val subtotalAmount: BigDecimal,
    val discountAmount: BigDecimal,
    val totalAmount: BigDecimal,
    val signatureStorageKey: String?,
    val signatureSha256: String?,
    val postedAt: Instant?,
    val idempotencyKey: String?,
    val note: String?,
    val salesChannel: String,
    val inventorySourceStockLocationId: UUID?,
    val deliveryMemo: String?,
    val details: List<SalesTransactionDetailDto> = emptyList(),
)
