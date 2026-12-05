package com.pharmacy.backend.purchase.dto

import com.pharmacy.backend.common.security.ActorDto
import java.time.LocalDate
import java.util.UUID

data class CreatePurchaseCommandDto(
    val actor: ActorDto,
    val supplierId: UUID,
    val stockLocationId: UUID,
    val transactionDate: LocalDate,
    val purchaserUserId: UUID,
    val lines: List<PurchaseLineCommandDto>,
    val note: String?,
    val idempotencyKey: String,
)
