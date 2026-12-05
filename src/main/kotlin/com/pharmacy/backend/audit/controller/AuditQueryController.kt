package com.pharmacy.backend.audit.controller

import com.pharmacy.backend.audit.dto.AuditHistoryPageDto
import com.pharmacy.backend.audit.dto.AuditHistoryQueryDto
import com.pharmacy.backend.audit.facade.AuditQueryFacade
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.LocalDate
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/audit-events")
class AuditQueryController(private val auditQueryFacade: AuditQueryFacade, private val jwtActorResolver: JwtActorResolver) {
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required=false) from: LocalDate?,
        @RequestParam(required=false) to: LocalDate?,
        @RequestParam(required=false) cursor: String?,
        @RequestParam(defaultValue="0") @Min(0) page: Int,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<AuditHistoryPageDto>> = ResponseEntity.ok(ApiResponse.success(
        auditQueryFacade.list(jwtActorResolver.resolve(authentication),AuditHistoryQueryDto(from,to,size,cursor,page)),
    ))
}
