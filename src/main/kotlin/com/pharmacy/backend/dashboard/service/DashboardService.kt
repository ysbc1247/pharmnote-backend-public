package com.pharmacy.backend.dashboard.service

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.dashboard.dto.DashboardSummaryDto
import com.pharmacy.backend.dashboard.dto.OperationalOverviewDto
import com.pharmacy.backend.dashboard.repository.OperationalOverviewRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import com.pharmacy.backend.dashboard.repository.DashboardAggregateProjection
import com.pharmacy.backend.dashboard.repository.DashboardQueryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DashboardService(
    private val dashboardQueryRepository: DashboardQueryRepository,
    private val authorizationService: AuthorizationService,
    private val operationalOverviewRepository: OperationalOverviewRepository,
    private val tenantService: TenantService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun get(actor: ActorDto): DashboardSummaryDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val aggregate = if (actor.role == AuthorizationService.ADMIN_ROLE) {
            dashboardQueryRepository.getAdminAggregate(actor.tenantId)
        } else {
            dashboardQueryRepository.getSalesAggregate(actor.tenantId, actor.userId)
        }
        return aggregate.toDto(
            includeCost = actor.role == AuthorizationService.ADMIN_ROLE,
        )
    }

    @Transactional(readOnly = true)
    fun getOperationalOverview(actor: ActorDto): OperationalOverviewDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val zone = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val today = LocalDate.now(clock.withZone(zone))
        return operationalOverviewRepository.get(actor.tenantId, today)
    }

    private fun DashboardAggregateProjection.toDto(includeCost: Boolean): DashboardSummaryDto =
        DashboardSummaryDto(
            inventoryQuantity = getInventoryQuantity(),
            inventoryValue = getInventoryValue().takeIf { includeCost },
            receivableBalance = getReceivableBalance(),
            salesTotal = getSalesTotal(),
            purchaseTotal = getPurchaseTotal().takeIf { includeCost },
            openOrderCount = getOpenOrderCount(),
            pendingCourierCount = getPendingCourierCount(),
        )
}
