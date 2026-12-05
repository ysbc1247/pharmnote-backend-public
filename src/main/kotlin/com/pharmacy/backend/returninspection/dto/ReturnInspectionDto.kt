package com.pharmacy.backend.returninspection.dto

import java.time.Instant
import java.util.UUID

data class ReturnInspectionDto(
    val id: UUID,
    val salesTransactionDetailId: UUID,
    val stockLocationId: UUID,
    val productVariantId: UUID,
    val quantity: Int,
    val status: String,
    val inspectedByUserId: UUID?,
    val inspectedAt: Instant?,
    val reason: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
