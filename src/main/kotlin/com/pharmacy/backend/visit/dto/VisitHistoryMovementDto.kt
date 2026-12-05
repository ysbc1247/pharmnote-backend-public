package com.pharmacy.backend.visit.dto

import java.util.UUID
import java.math.BigDecimal
import java.time.Instant

data class VisitHistoryMovementDto(
    val id: UUID,
    val transactionId: UUID,
    val transactionLineId: UUID?,
    val originalMovementId: UUID?,
    val productVariantId: UUID,
    val stockLocationId: UUID,
    val stockLocationName: String?,
    val quantityDelta: Int,
    val occurredAt: Instant,
)
