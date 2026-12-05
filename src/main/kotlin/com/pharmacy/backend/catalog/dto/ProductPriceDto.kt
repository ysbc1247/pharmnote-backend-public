package com.pharmacy.backend.catalog.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ProductPriceDto(
    val id: UUID,
    val productId: UUID,
    val unitPrice: BigDecimal,
    val priceType: String,
    val effectiveFrom: LocalDate,
    val effectiveTo: LocalDate?,
    val status: String,
    val createdAt: Instant,
    val createdBy: UUID,
    val changeReason: String?,
    val updatedAt: Instant,
)
