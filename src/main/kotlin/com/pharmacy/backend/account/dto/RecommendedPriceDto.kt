package com.pharmacy.backend.account.dto

import java.math.BigDecimal
import java.util.UUID

data class RecommendedPriceDto(
    val accountId: UUID,
    val productId: UUID,
    val recommendedPrice: BigDecimal,
    val source: String,
    val candidates: List<PriceCandidateDto>,
)
