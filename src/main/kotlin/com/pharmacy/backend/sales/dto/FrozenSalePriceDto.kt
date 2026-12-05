package com.pharmacy.backend.sales.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Server-owned recommendation and override provenance, never an HTTP request model. */
data class FrozenSalePriceDto(
    val recommendedPrice: BigDecimal,
    val sourceType: String,
    val sourceId: UUID,
    val referenceDate: LocalDate,
    val overriddenByUserId: UUID? = null,
    val overriddenAt: Instant? = null,
)
