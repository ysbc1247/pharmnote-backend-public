package com.pharmacy.backend.reporting.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.reporting.dto.SalesPerformanceReportDto
import com.pharmacy.backend.reporting.repository.SalesPerformanceRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SalesPerformanceService(
    private val repository: SalesPerformanceRepository,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
) {
    @Transactional(readOnly = true)
    fun get(
        actor: ActorDto,
        fromDate: LocalDate,
        toDate: LocalDate,
        channel: String,
    ): SalesPerformanceReportDto {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        if (toDate.isBefore(fromDate) || ChronoUnit.DAYS.between(fromDate, toDate) > MAX_RANGE_DAYS) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val ownerFilter = actor.userId.takeIf { actor.role == AuthorizationService.SALES_REP_ROLE }
        val zoneId = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val fromInstant = fromDate.atStartOfDay(zoneId).toInstant()
        val toInstant = toDate.plusDays(1).atStartOfDay(zoneId).toInstant()
        val aggregate = repository.aggregate(actor.tenantId, ownerFilter, fromInstant, toInstant, fromDate, toDate.plusDays(1), channel)
        return SalesPerformanceReportDto(
            fromDate = fromDate,
            toDate = toDate,
            channel = channel,
            salesAmount = aggregate.salesAmount,
            paymentAmount = aggregate.paymentAmount,
            receivableBalance = aggregate.receivableBalance,
            salesRepProfit = aggregate.salesRepProfit,
            returnAmount = aggregate.returnAmount,
            sampleAmount = aggregate.sampleAmount,
            channelBreakdown = repository.channelBreakdown(actor.tenantId, ownerFilter, fromInstant, toInstant, fromDate, toDate.plusDays(1), channel),
        )
    }

    private companion object {
        const val MAX_RANGE_DAYS = 366L
    }
}
