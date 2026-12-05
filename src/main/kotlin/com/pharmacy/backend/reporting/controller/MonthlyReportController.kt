package com.pharmacy.backend.reporting.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.reporting.controller.response.MonthlyReportResponse
import com.pharmacy.backend.reporting.controller.response.SalesPerformanceResponse
import com.pharmacy.backend.reporting.facade.MonthlyReportFacade
import com.pharmacy.backend.reporting.facade.SalesPerformanceFacade
import jakarta.validation.constraints.Pattern
import java.time.LocalDate
import java.time.YearMonth
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/reports")
class MonthlyReportController(
    private val facade: MonthlyReportFacade,
    private val salesPerformanceFacade: SalesPerformanceFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @GetMapping("/monthly")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun get(
        authentication: JwtAuthenticationToken,
        @RequestParam
        @DateTimeFormat(pattern = "yyyy-MM")
        month: YearMonth,
    ): ResponseEntity<ApiResponse<MonthlyReportResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        return ResponseEntity.ok(
            ApiResponse.success(
                MonthlyReportResponse.from(
                    facade.get(actor, month),
                    actor.role == AuthorizationService.ADMIN_ROLE,
                ),
            ),
        )
    }

    @GetMapping("/sales-performance")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getSalesPerformance(
        authentication: JwtAuthenticationToken,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) fromDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) toDate: LocalDate,
        @RequestParam(defaultValue = "all")
        @Pattern(regexp = "all|visit_sale|courier_sale|manual_sale|other_sale")
        channel: String,
    ): ResponseEntity<ApiResponse<SalesPerformanceResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        return ResponseEntity.ok(
            ApiResponse.success(
                SalesPerformanceResponse.from(
                    salesPerformanceFacade.get(actor, fromDate, toDate, channel),
                ),
            ),
        )
    }
}
