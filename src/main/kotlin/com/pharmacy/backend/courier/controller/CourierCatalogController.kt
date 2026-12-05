package com.pharmacy.backend.courier.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.courier.dto.CourierCatalogProductDto
import com.pharmacy.backend.courier.facade.CourierFacade
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/courier-catalog")
@PreAuthorize("hasRole('SALES_REP')")
class CourierCatalogController(
    private val facade: CourierFacade,
    private val actors: JwtActorResolver,
) {
    @GetMapping("/suppliers/{supplierId}/products")
    fun products(authentication: JwtAuthenticationToken, @PathVariable supplierId: UUID): ResponseEntity<ApiResponse<List<CourierCatalogProductDto>>> =
        ResponseEntity.ok(ApiResponse.success(facade.catalogProducts(actors.resolve(authentication), supplierId)))
}
