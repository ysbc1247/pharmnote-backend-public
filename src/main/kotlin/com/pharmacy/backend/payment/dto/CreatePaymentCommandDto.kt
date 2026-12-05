package com.pharmacy.backend.payment.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CreatePaymentCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val salesTransactionId: UUID?,
    val paymentMethod: String,
    val amount: BigDecimal,
    val paidAt: Instant,
    val reference: String?,
    val idempotencyKey: String,
)
