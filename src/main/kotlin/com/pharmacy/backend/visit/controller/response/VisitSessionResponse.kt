package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitSessionDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class VisitSessionResponse(
    val id: UUID,
    val accountId: UUID,
    val salesRepUserId: UUID,
    val visitScheduleId: UUID?,
    val status: String,
    val startedAt: Instant,
    val lastSavedAt: Instant,
    val finalizedAt: Instant?,
    val vehicleCheckedAt: Instant?,
    val preparationConfirmedAt: Instant?,
    val clientConfirmedAt: Instant?,
    val clientConfirmationMethod: String?,
    val restockCompletedAt: Instant?,
    val restockCompletedByUserId: UUID?,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val receivableBalanceAfter: BigDecimal?,
    val note: String?,
    val idempotencyKey: String?,
    val version: Long,
    val details: List<VisitSessionDetailResponse>,
) {
    companion object {
        fun from(dto: VisitSessionDto): VisitSessionResponse = VisitSessionResponse(
            id = dto.id,
            accountId = dto.accountId,
            salesRepUserId = dto.salesRepUserId,
            visitScheduleId = dto.visitScheduleId,
            status = dto.status,
            startedAt = dto.startedAt,
            lastSavedAt = dto.lastSavedAt,
            finalizedAt = dto.finalizedAt,
            vehicleCheckedAt = dto.vehicleCheckedAt,
            preparationConfirmedAt = dto.preparationConfirmedAt,
            clientConfirmedAt = dto.clientConfirmedAt,
            clientConfirmationMethod = dto.clientConfirmationMethod,
            restockCompletedAt = dto.restockCompletedAt,
            restockCompletedByUserId = dto.restockCompletedByUserId,
            saleAmount = dto.saleAmount,
            returnAmount = dto.returnAmount,
            sampleAmount = dto.sampleAmount,
            paymentAmount = dto.paymentAmount,
            receivableBalanceAfter = dto.receivableBalanceAfter,
            note = dto.note,
            idempotencyKey = dto.idempotencyKey,
            version = dto.version,
            details = dto.details.map(VisitSessionDetailResponse::from),
        )
    }
}
