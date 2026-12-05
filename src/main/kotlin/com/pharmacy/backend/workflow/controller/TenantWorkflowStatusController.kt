package com.pharmacy.backend.workflow.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.workflow.controller.response.TenantWorkflowStatusResponse
import com.pharmacy.backend.workflow.facade.TenantWorkflowStatusFacade
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/workflow-statuses")
class TenantWorkflowStatusController(
    private val tenantWorkflowStatusFacade: TenantWorkflowStatusFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) workflowType: String?,
    ): ResponseEntity<ApiResponse<List<TenantWorkflowStatusResponse>>> =
        ResponseEntity.ok(
            ApiResponse.success(
                tenantWorkflowStatusFacade.list(
                    actor = jwtActorResolver.resolve(authentication),
                    workflowType = workflowType,
                ).map(TenantWorkflowStatusResponse::from),
            ),
        )
}
