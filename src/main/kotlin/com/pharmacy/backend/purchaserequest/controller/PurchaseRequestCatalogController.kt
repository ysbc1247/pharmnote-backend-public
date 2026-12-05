package com.pharmacy.backend.purchaserequest.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestCatalogProductDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestCatalogSupplierDto
import com.pharmacy.backend.purchaserequest.facade.PurchaseRequestFacade
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/purchase-request-catalog")
@PreAuthorize("hasRole('SALES_REP')")
class PurchaseRequestCatalogController(
    private val facade: PurchaseRequestFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @GetMapping("/suppliers")
    fun suppliers(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<List<PurchaseRequestCatalogSupplierDto>>> =
        ResponseEntity.ok(
            ApiResponse.success(
                facade.listSuppliers(jwtActorResolver.resolve(authentication)),
            ),
        )

    @GetMapping("/suppliers/{supplierId}/products")
    fun products(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @RequestParam(required = false) search: String?,
    ): ResponseEntity<ApiResponse<List<PurchaseRequestCatalogProductDto>>> =
        ResponseEntity.ok(
            ApiResponse.success(
                facade.listProducts(
                    actor = jwtActorResolver.resolve(authentication),
                    supplierId = supplierId,
                    search = search,
                ),
            ),
        )
}
