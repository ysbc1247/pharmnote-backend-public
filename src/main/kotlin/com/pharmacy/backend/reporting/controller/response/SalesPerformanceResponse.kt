package com.pharmacy.backend.reporting.controller.response

import com.pharmacy.backend.reporting.dto.SalesPerformanceReportDto
import java.math.BigDecimal
import java.time.LocalDate

data class SalesPerformanceResponse(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val channel: String,
    val salesAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val receivableBalance: BigDecimal,
    val salesRepProfit: BigDecimal,
    val returnAmount: BigDecimal,
    val sampleAmount: BigDecimal,
    val channelBreakdown: List<SalesChannelAmountResponse>,
) {
    companion object {
        fun from(dto: SalesPerformanceReportDto) = SalesPerformanceResponse(
            fromDate = dto.fromDate,
            toDate = dto.toDate,
            channel = dto.channel,
            salesAmount = dto.salesAmount,
            paymentAmount = dto.paymentAmount,
            receivableBalance = dto.receivableBalance,
            salesRepProfit = dto.salesRepProfit,
            returnAmount = dto.returnAmount,
            sampleAmount = dto.sampleAmount,
            channelBreakdown = dto.channelBreakdown.map {
                SalesChannelAmountResponse(channel = it.channel, salesAmount = it.salesAmount)
            },
        )
    }
}

data class SalesChannelAmountResponse(
    val channel: String,
    val salesAmount: BigDecimal,
)
