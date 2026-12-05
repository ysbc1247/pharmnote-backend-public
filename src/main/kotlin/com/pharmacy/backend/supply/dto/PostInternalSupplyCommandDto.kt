package com.pharmacy.backend.supply.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class PostInternalSupplyCommandDto(
    val actor: ActorDto,
    val supplyId: UUID,
    val expectedVersion: Long? = null,
    val idempotencyKey: String? = null,
    val negativeStockConfirmed: Boolean = false,
    val negativeStockReasonCode: String? = null,
    val negativeStockReasonDetail: String? = null,
)
