package com.pharmacy.backend.catalog.controller

import com.pharmacy.backend.catalog.controller.response.ProductCategoryResponse
import com.pharmacy.backend.catalog.facade.ProductCategoryFacade
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import io.swagger.v3.oas.annotations.Operation
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/product-categories")
class ProductCategoryController(
    private val productCategoryFacade: ProductCategoryFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @Operation(operationId = "listProductCategories")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) active: Boolean?,
    ): ResponseEntity<ApiResponse<List<ProductCategoryResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            productCategoryFacade.list(jwtActorResolver.resolve(authentication), active)
                .map(ProductCategoryResponse::from),
        ),
    )
}
