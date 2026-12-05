package com.pharmacy.backend.dashboard.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.dashboard.controller.response.DashboardSummaryResponse
import com.pharmacy.backend.dashboard.controller.response.OperationalOverviewResponse
import io.swagger.v3.oas.annotations.Operation
import com.pharmacy.backend.dashboard.facade.DashboardFacade
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/dashboard")
class DashboardController(
    private val dashboardFacade: DashboardFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @Operation(operationId = "getAdminOperationalOverview")
    @GetMapping("/operational-overview")
    @PreAuthorize("hasRole('ADMIN')")
    fun getOperationalOverview(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<OperationalOverviewResponse>> = ResponseEntity.ok(
        ApiResponse.success(OperationalOverviewResponse.from(
            dashboardFacade.getOperationalOverview(jwtActorResolver.resolve(authentication)),
        )),
    )

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getSummary(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<DashboardSummaryResponse>> =
        ResponseEntity.ok(
            ApiResponse.success(
                DashboardSummaryResponse.from(
                    dashboardFacade.get(jwtActorResolver.resolve(authentication)),
                ),
            ),
        )
}
