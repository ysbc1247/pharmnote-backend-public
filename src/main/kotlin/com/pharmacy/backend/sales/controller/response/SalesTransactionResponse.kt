package com.pharmacy.backend.sales.controller.response

import com.pharmacy.backend.sales.dto.SalesTransactionDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class SalesTransactionResponse(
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
    val postedAt: Instant?,
    val idempotencyKey: String?,
    val note: String?,
    val salesChannel: String,
    val inventorySourceStockLocationId: UUID?,
    val deliveryMemo: String?,
    val details: List<SalesTransactionDetailResponse>,
) {
    companion object {
        fun from(
            dto: SalesTransactionDto,
            includeCompanyCost: Boolean,
        ): SalesTransactionResponse =
            SalesTransactionResponse(
                id = dto.id,
                accountId = dto.accountId,
                salesRepUserId = dto.salesRepUserId,
                visitSessionId = dto.visitSessionId,
                courierShipmentId = dto.courierShipmentId,
                originalTransactionId = dto.originalTransactionId,
                transactionType = dto.transactionType,
                status = dto.status,
                transactionAt = dto.transactionAt,
                subtotalAmount = dto.subtotalAmount,
                discountAmount = dto.discountAmount,
                totalAmount = dto.totalAmount,
                postedAt = dto.postedAt,
                idempotencyKey = dto.idempotencyKey,
                note = dto.note,
                salesChannel = dto.salesChannel,
                inventorySourceStockLocationId = dto.inventorySourceStockLocationId,
                deliveryMemo = dto.deliveryMemo,
                details = dto.details.map {
                    SalesTransactionDetailResponse.from(it, includeCompanyCost)
                },
            )
    }
}
