package com.pharmacy.backend.dashboard.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.dashboard.dto.DashboardSummaryDto
import com.pharmacy.backend.dashboard.dto.OperationalOverviewDto
import com.pharmacy.backend.dashboard.service.DashboardService
import org.springframework.stereotype.Component

@Component
class DashboardFacade(
    private val dashboardService: DashboardService,
) {
    fun getOperationalOverview(actor: ActorDto): OperationalOverviewDto = dashboardService.getOperationalOverview(actor)

    fun get(actor: ActorDto): DashboardSummaryDto = dashboardService.get(actor)
}
