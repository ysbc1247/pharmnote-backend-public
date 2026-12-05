package com.pharmacy.backend.visit.dto

import java.util.UUID

data class FinalizeVisitSessionDto(
    val sessionId: UUID,
    val status: String,
    val salesTransactionIds: List<UUID>,
    val orderRequestIds: List<UUID>,
    val paymentId: UUID?,
)
