package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.RecommendedPriceDto
import java.math.BigDecimal
import java.util.UUID

data class RecommendedPriceResponse(
    val accountId: UUID,
    val productId: UUID,
    val recommendedPrice: BigDecimal,
    val source: String,
    val candidates: List<PriceCandidateResponse>,
) {
    companion object {
        fun from(dto: RecommendedPriceDto): RecommendedPriceResponse =
            RecommendedPriceResponse(
                accountId = dto.accountId,
                productId = dto.productId,
                recommendedPrice = dto.recommendedPrice,
                source = dto.source,
                candidates = dto.candidates.map(PriceCandidateResponse::from),
            )
    }
}
