package com.pharmacy.backend.supply.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class ReverseInternalSupplyCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val reason: String,
    val idempotencyKey: String,
)
