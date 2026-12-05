package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class CreateProductPriceCommandDto(
    val actor: ActorDto,
    val productId: UUID,
    val unitPrice: BigDecimal,
    val priceType: String,
    val effectiveFrom: LocalDate,
    val changeReason: String,
    val effectiveTo: LocalDate? = null,
)
