package com.pharmacy.backend.inventory.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.inventory.controller.response.StockLocationResponse
import com.pharmacy.backend.inventory.facade.InventoryFacade
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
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
@RequestMapping("/api/v1/stock-locations")
class StockLocationController(
    private val inventoryFacade: InventoryFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<StockLocationResponse>>> {
        val result = inventoryFacade.listLocations(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(StockLocationResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/central-courier-source")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun centralCourierSource(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<StockLocationResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            StockLocationResponse.from(
                inventoryFacade.getCentralCourierSource(jwtActorResolver.resolve(authentication)),
            ),
        ),
    )
}
