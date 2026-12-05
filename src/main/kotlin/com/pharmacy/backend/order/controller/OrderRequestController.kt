package com.pharmacy.backend.order.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.order.controller.request.UpdateOrderRequest
import com.pharmacy.backend.order.controller.response.OrderRequestResponse
import com.pharmacy.backend.order.dto.UpdateOrderRequestCommandDto
import com.pharmacy.backend.order.facade.OrderRequestFacade
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1")
class OrderRequestController(
    private val orderRequestFacade: OrderRequestFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping("/order-requests")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun overview(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) from: java.time.LocalDate?,
        @RequestParam(required = false) to: java.time.LocalDate?,
        @RequestParam(required = false) accountId: UUID?,
        @RequestParam(defaultValue = "pending") status: String,
        @RequestParam(defaultValue = "false") includePrevious: Boolean,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "100") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<com.pharmacy.backend.order.dto.OrderOverviewDto>> = ResponseEntity.ok(ApiResponse.success(
        orderRequestFacade.overview(jwtActorResolver.resolve(authentication), com.pharmacy.backend.order.dto.OrderOverviewQueryDto(from, to, accountId, status, includePrevious, search, page, size))))

    @GetMapping("/accounts/{accountId}/order-requests")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<OrderRequestResponse>>> {
        val result = orderRequestFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            accountId = accountId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(OrderRequestResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @PutMapping("/order-requests/{requestId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: UpdateOrderRequest,
    ): ResponseEntity<ApiResponse<OrderRequestResponse>> {
        val updated = orderRequestFacade.update(
            UpdateOrderRequestCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                requestId = requestId,
                fulfilledQuantity = request.fulfilledQuantity,
                fulfillmentMethod = request.fulfillmentMethod,
                status = request.status,
                note = request.note,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(OrderRequestResponse.from(updated)))
    }
}
