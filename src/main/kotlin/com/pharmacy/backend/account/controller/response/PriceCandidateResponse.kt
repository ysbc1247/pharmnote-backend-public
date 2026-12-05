package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.PriceCandidateDto
import java.math.BigDecimal
import java.time.LocalDate

data class PriceCandidateResponse(
    val source: String,
    val price: BigDecimal,
    val effectiveDate: LocalDate,
) {
    companion object {
        fun from(dto: PriceCandidateDto): PriceCandidateResponse = PriceCandidateResponse(
            source = dto.source,
            price = dto.price,
            effectiveDate = dto.effectiveDate,
        )
    }
}
