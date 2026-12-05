package com.pharmacy.backend.courier.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.courier.controller.response.CourierRequestResponse
import com.pharmacy.backend.courier.dto.AdminCourierListQueryDto
import com.pharmacy.backend.courier.dto.AdminCourierOverviewDto
import com.pharmacy.backend.courier.facade.CourierFacade
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.LocalDate
import java.util.UUID
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/admin/courier-requests")
@PreAuthorize("hasRole('ADMIN')")
class AdminCourierRequestController(
    private val courierFacade: CourierFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @GetMapping
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) salesRepUserId: UUID?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        requestedFrom: LocalDate?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        requestedTo: LocalDate?,
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) accountId: UUID?,
        @RequestParam(defaultValue = "false") stockShortageOnly: Boolean,
    ): ResponseEntity<ApiResponse<List<CourierRequestResponse>>> {
        val result = courierFacade.listAdminCentral(
            actor = jwtActorResolver.resolve(authentication),
            query = AdminCourierListQueryDto(
                page = page,
                size = size,
                status = status,
                salesRepUserId = salesRepUserId,
                requestedFrom = requestedFrom,
                requestedTo = requestedTo,
                search = search,
                accountId = accountId,
                stockShortageOnly = stockShortageOnly,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(CourierRequestResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/overview")
    fun overview(authentication: JwtAuthenticationToken): ResponseEntity<ApiResponse<AdminCourierOverviewDto>> =
        ResponseEntity.ok(ApiResponse.success(courierFacade.adminOverview(jwtActorResolver.resolve(authentication))))

    @GetMapping("/{requestId}")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.getAdminCentral(
                    actor = jwtActorResolver.resolve(authentication),
                    requestId = requestId,
                ),
            ),
        ),
    )
}
