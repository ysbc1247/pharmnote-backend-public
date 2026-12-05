package com.pharmacy.backend.inventory.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.controller.request.InventoryAdjustmentRequest
import com.pharmacy.backend.inventory.controller.response.InventoryMovementResponse
import com.pharmacy.backend.inventory.controller.response.StockBalanceResponse
import com.pharmacy.backend.inventory.dto.InventoryAdjustmentCommandDto
import com.pharmacy.backend.inventory.facade.InventoryFacade
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/inventory")
class InventoryController(
    private val inventoryFacade: InventoryFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping("/balances")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listBalances(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) locationId: UUID?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<StockBalanceResponse>>> {
        val actor = jwtActorResolver.resolve(authentication)
        val result = inventoryFacade.listBalances(
            actor = actor,
            locationId = locationId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map {
                    StockBalanceResponse.from(
                        it,
                        includeCost = actor.role == AuthorizationService.ADMIN_ROLE,
                    )
                },
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listMovements(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) locationId: UUID?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<InventoryMovementResponse>>> {
        val actor = jwtActorResolver.resolve(authentication)
        val result = inventoryFacade.listMovements(
            actor = actor,
            locationId = locationId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map {
                    InventoryMovementResponse.from(
                        it,
                        includeCost = actor.role == AuthorizationService.ADMIN_ROLE,
                    )
                },
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasRole('ADMIN')")
    fun adjust(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: InventoryAdjustmentRequest,
    ): ResponseEntity<ApiResponse<InventoryMovementResponse>> {
        val movement = inventoryFacade.adjust(
            InventoryAdjustmentCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                stockLocationId = request.stockLocationId,
                productVariantId = request.productVariantId,
                signedQuantity = request.signedQuantity,
                unitCost = request.unitCost,
                reason = request.reason,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(InventoryMovementResponse.from(movement)))
    }
}
