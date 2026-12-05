package com.pharmacy.backend.reporting.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.reporting.dto.MonthlyReportDto
import com.pharmacy.backend.reporting.service.MonthlyReportService
import java.time.YearMonth
import org.springframework.stereotype.Component

@Component
class MonthlyReportFacade(
    private val service: MonthlyReportService,
) {
    fun get(actor: ActorDto, month: YearMonth): MonthlyReportDto = service.get(actor, month)
}
