package com.pharmacy.backend.supply.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate
import java.util.UUID

data class CreateInternalSupplyCommandDto(
    val actor: ActorDto,
    val fromStockLocationId: UUID,
    val toStockLocationId: UUID,
    val supplyDate: LocalDate,
    val lines: List<InternalSupplyLineCommandDto>,
    val note: String?,
    val idempotencyKey: String,
)
