package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalSupplyDto(
    val id: UUID,
    val fromStockLocationId: UUID,
    val toStockLocationId: UUID?,
    val originalTransactionId: UUID?,
    val status: String,
    val supplyDate: LocalDate,
    val totalValue: BigDecimal,
    val postedAt: Instant?,
    val postedByUserId: UUID?,
    val receivedAt: Instant?,
    val receivedByUserId: UUID?,
    val idempotencyKey: String?,
    val note: String?,
    val internalSupplyNo: String,
    val salesRepUserId: UUID,
    val releaseModeSnapshot: String,
    val revisionNo: Int,
    val entityVersion: Long,
    val submittedAt: Instant?,
    val reviewStartedAt: Instant?,
    val reviewedByUserId: UUID?,
    val returnedAt: Instant?,
    val returnReason: String?,
    val negativeStockConfirmed: Boolean,
    val negativeStockReasonCode: String?,
    val negativeStockReasonDetail: String?,
    val finalTradeStatementId: UUID?,
    val internalReceivableLedgerId: UUID?,
    val details: List<InternalSupplyDetailDto> = emptyList(),
)
