package com.pharmacy.backend.supply.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class ReceiveInternalSupplyCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val idempotencyKey: String,
)
