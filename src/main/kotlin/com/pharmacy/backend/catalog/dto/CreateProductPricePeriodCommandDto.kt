package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class CreateProductPricePeriodCommandDto(
    val actor: ActorDto,
    val productId: UUID,
    val defaultSaleUnitPrice: BigDecimal,
    val dispatchUnitPrice: BigDecimal,
    val recommendedRetailUnitPrice: BigDecimal,
    val effectiveFrom: LocalDate,
    val effectiveTo: LocalDate?,
    val changeReason: String,
)
