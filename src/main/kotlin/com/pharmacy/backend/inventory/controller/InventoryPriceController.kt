package com.pharmacy.backend.inventory.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.inventory.dto.InventoryPriceHistoryQuery
import com.pharmacy.backend.inventory.facade.InventoryPriceFacade
import java.util.UUID
import org.springdoc.core.annotations.ParameterObject
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/inventory-prices")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
class InventoryPriceController(private val facade: InventoryPriceFacade, private val actors: JwtActorResolver) {
    @GetMapping
    fun summaries(authentication: JwtAuthenticationToken, @RequestParam variantIds: List<UUID>) =
        ApiResponse.success(facade.summaries(actors.resolve(authentication), variantIds))

    @GetMapping("/{variantId}/history/{kind}")
    fun history(authentication: JwtAuthenticationToken, @PathVariable variantId: UUID, @PathVariable kind: String,
        @ParameterObject @ModelAttribute query: InventoryPriceHistoryQuery) =
        ApiResponse.success(facade.history(actors.resolve(authentication), variantId, kind, query))
}
