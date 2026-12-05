package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalReceivableReport
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

@Schema(name = "InternalReceivableReport")
data class InternalReceivableReportResponse(
    val owners: List<InternalReceivableOwnerRowResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Long,
    val summary: InternalReceivableSummaryResponse,
    val filteredEntryCount: Long,
    val filteredAmountDelta: BigDecimal,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val timezone: String,
    val generatedAt: Instant,
) {
    companion object {
        fun from(dto: InternalReceivableReport) = InternalReceivableReportResponse(
            owners = dto.owners.map(InternalReceivableOwnerRowResponse::from),
            page = dto.page,
            size = dto.size,
            totalElements = dto.totalElements,
            totalPages = dto.totalPages,
            summary = dto.summary.let(InternalReceivableSummaryResponse::from),
            filteredEntryCount = dto.filteredEntryCount,
            filteredAmountDelta = dto.filteredAmountDelta,
            fromDate = dto.fromDate,
            toDate = dto.toDate,
            timezone = dto.timezone,
            generatedAt = dto.generatedAt,
        )
    }
}
