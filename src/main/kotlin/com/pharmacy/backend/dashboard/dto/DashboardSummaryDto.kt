package com.pharmacy.backend.dashboard.dto

import java.math.BigDecimal

data class DashboardSummaryDto(
    val inventoryQuantity: Long,
    val inventoryValue: BigDecimal?,
    val receivableBalance: BigDecimal,
    val salesTotal: BigDecimal,
    val purchaseTotal: BigDecimal?,
    val openOrderCount: Long,
    val pendingCourierCount: Long,
)
