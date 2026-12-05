package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalSupplyDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalSupplyResponse(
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
    val version: Long,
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
    val details: List<InternalSupplyDetailResponse>,
) {
    companion object {
        fun from(dto: InternalSupplyDto, includeCompanyCost: Boolean): InternalSupplyResponse = InternalSupplyResponse(
            id = dto.id,
            fromStockLocationId = dto.fromStockLocationId,
            toStockLocationId = dto.toStockLocationId,
            originalTransactionId = dto.originalTransactionId,
            status = dto.status,
            supplyDate = dto.supplyDate,
            totalValue = dto.totalValue,
            postedAt = dto.postedAt,
            postedByUserId = dto.postedByUserId,
            receivedAt = dto.receivedAt,
            receivedByUserId = dto.receivedByUserId,
            idempotencyKey = dto.idempotencyKey,
            note = dto.note,
            internalSupplyNo = dto.internalSupplyNo,
            salesRepUserId = dto.salesRepUserId,
            releaseModeSnapshot = dto.releaseModeSnapshot,
            revisionNo = dto.revisionNo,
            version = dto.entityVersion,
            submittedAt = dto.submittedAt,
            reviewStartedAt = dto.reviewStartedAt,
            reviewedByUserId = dto.reviewedByUserId,
            returnedAt = dto.returnedAt,
            returnReason = dto.returnReason,
            negativeStockConfirmed = dto.negativeStockConfirmed,
            negativeStockReasonCode = dto.negativeStockReasonCode,
            negativeStockReasonDetail = dto.negativeStockReasonDetail,
            finalTradeStatementId = dto.finalTradeStatementId,
            internalReceivableLedgerId = dto.internalReceivableLedgerId,
            details = dto.details.map { InternalSupplyDetailResponse.from(it, includeCompanyCost) },
        )
    }
}
