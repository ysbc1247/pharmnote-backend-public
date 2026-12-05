package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalReceivableSummary
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal

@Schema(name = "InternalReceivableSummary")
data class InternalReceivableSummaryResponse(
    val currentBalance: BigDecimal,
    val positiveOwnerCount: Long,
    val openingBalance: BigDecimal,
    val increaseAmount: BigDecimal,
    val cancellationAmount: BigDecimal,
    val closingBalance: BigDecimal,
) {
    companion object {
        fun from(dto: InternalReceivableSummary) = InternalReceivableSummaryResponse(
            currentBalance = dto.currentBalance,
            positiveOwnerCount = dto.positiveOwnerCount,
            openingBalance = dto.openingBalance,
            increaseAmount = dto.increaseAmount,
            cancellationAmount = dto.cancellationAmount,
            closingBalance = dto.closingBalance,
        )
    }
}
