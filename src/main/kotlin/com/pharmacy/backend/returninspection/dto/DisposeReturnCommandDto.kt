package com.pharmacy.backend.returninspection.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class DisposeReturnCommandDto(
    val actor: ActorDto,
    val inspectionId: UUID,
    val disposition: String,
    val destinationStockLocationId: UUID?,
    val reason: String,
    val idempotencyKey: String,
)
