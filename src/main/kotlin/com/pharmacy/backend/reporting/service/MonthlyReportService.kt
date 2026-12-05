package com.pharmacy.backend.reporting.service

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.reporting.dto.MonthlyReportDto
import com.pharmacy.backend.reporting.repository.MonthlyReportRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.YearMonth
import java.time.ZoneId
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class MonthlyReportService(
    private val repository: MonthlyReportRepository,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
) {
    @Transactional(readOnly = true)
    fun get(actor: ActorDto, month: YearMonth): MonthlyReportDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val ownerFilter = actor.userId.takeIf {
            actor.role == AuthorizationService.SALES_REP_ROLE
        }
        val from = month.atDay(1)
        val to = month.plusMonths(1).atDay(1)
        val zoneId = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        return MonthlyReportDto(
            month = month,
            purchaseBySupplier = repository.purchaseBySupplier(
                actor.tenantId,
                from,
                to,
                ownerFilter,
            ),
            purchaseByPurchaser = repository.purchaseByPurchaser(
                actor.tenantId,
                from,
                to,
                ownerFilter,
            ),
            internalSupplyBySalesRep = repository.internalSupplyBySalesRep(
                actor.tenantId,
                from,
                to,
                ownerFilter,
            ),
            productProfitability = repository.productProfitability(
                actor.tenantId,
                from,
                to,
                ownerFilter,
                from.atStartOfDay(zoneId).toInstant(),
                to.atStartOfDay(zoneId).toInstant(),
            ),
        )
    }
}
