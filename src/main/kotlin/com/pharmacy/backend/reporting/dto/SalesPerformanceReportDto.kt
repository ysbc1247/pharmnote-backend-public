package com.pharmacy.backend.reporting.dto

import java.math.BigDecimal
import java.time.LocalDate

data class SalesPerformanceReportDto(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val channel: String,
    val salesAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val receivableBalance: BigDecimal,
    val salesRepProfit: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
    val channelBreakdown: List<SalesChannelAmountDto>,
)

data class SalesPerformanceAggregateDto(
    val salesAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val receivableBalance: BigDecimal,
    val salesRepProfit: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
)

data class SalesChannelAmountDto(
    val channel: String,
    val salesAmount: BigDecimal,
)
