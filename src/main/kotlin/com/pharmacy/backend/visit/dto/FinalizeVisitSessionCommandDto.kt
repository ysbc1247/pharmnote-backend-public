package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class FinalizeVisitSessionCommandDto(
    val actor: ActorDto,
    val sessionId: UUID,
    val discountAmount: BigDecimal,
    val paymentMethod: String?,
    val paymentAmount: BigDecimal?,
    val note: String?,
    val idempotencyKey: String,
)
