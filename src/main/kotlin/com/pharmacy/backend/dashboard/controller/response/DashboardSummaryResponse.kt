package com.pharmacy.backend.dashboard.controller.response

import com.pharmacy.backend.dashboard.dto.DashboardSummaryDto
import java.math.BigDecimal

data class DashboardSummaryResponse(
    val inventoryQuantity: Long,
    val inventoryValue: BigDecimal?,
    val receivableBalance: BigDecimal,
    val salesTotal: BigDecimal,
    val purchaseTotal: BigDecimal?,
    val openOrderCount: Long,
    val pendingCourierCount: Long,
) {
    companion object {
        fun from(dto: DashboardSummaryDto): DashboardSummaryResponse =
            DashboardSummaryResponse(
                inventoryQuantity = dto.inventoryQuantity,
                inventoryValue = dto.inventoryValue,
                receivableBalance = dto.receivableBalance,
                salesTotal = dto.salesTotal,
                purchaseTotal = dto.purchaseTotal,
                openOrderCount = dto.openOrderCount,
                pendingCourierCount = dto.pendingCourierCount,
            )
    }
}
