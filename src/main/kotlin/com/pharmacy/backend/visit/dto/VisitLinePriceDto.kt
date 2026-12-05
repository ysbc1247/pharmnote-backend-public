package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.sales.dto.FrozenSalePriceDto
import java.math.BigDecimal

data class VisitLinePriceDto(
    val frozen: FrozenSalePriceDto?,
    val actualPrice: BigDecimal,
    val overrideReason: String?,
    val linkedReturnAmount: BigDecimal? = null,
)
