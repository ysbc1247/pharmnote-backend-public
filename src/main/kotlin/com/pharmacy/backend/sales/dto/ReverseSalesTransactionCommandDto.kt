package com.pharmacy.backend.sales.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class ReverseSalesTransactionCommandDto(
    val actor: ActorDto,
    val transactionId: UUID,
    val reason: String,
    val idempotencyKey: String,
)
