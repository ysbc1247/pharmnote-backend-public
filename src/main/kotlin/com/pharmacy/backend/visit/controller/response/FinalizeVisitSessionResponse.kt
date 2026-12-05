package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.FinalizeVisitSessionDto
import java.util.UUID

data class FinalizeVisitSessionResponse(
    val sessionId: UUID,
    val status: String,
    val salesTransactionIds: List<UUID>,
    val orderRequestIds: List<UUID>,
    val paymentId: UUID?,
) {
    companion object {
        fun from(dto: FinalizeVisitSessionDto): FinalizeVisitSessionResponse =
            FinalizeVisitSessionResponse(
                sessionId = dto.sessionId,
                status = dto.status,
                salesTransactionIds = dto.salesTransactionIds,
                orderRequestIds = dto.orderRequestIds,
                paymentId = dto.paymentId,
            )
    }
}
