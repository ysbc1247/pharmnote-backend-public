package com.pharmacy.backend.payment.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class ReversePaymentCommandDto(
    val actor: ActorDto,
    val paymentId: UUID,
    val reason: String,
    val idempotencyKey: String,
)
