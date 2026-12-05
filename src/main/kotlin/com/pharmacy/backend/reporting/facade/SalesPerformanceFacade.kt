package com.pharmacy.backend.reporting.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.reporting.dto.SalesPerformanceReportDto
import com.pharmacy.backend.reporting.service.SalesPerformanceService
import java.time.LocalDate
import org.springframework.stereotype.Component

@Component
class SalesPerformanceFacade(
    private val service: SalesPerformanceService,
) {
    fun get(actor: ActorDto, fromDate: LocalDate, toDate: LocalDate, channel: String): SalesPerformanceReportDto =
        service.get(actor, fromDate, toDate, channel)
}
