package com.pharmacy.backend.catalog.controller

import com.pharmacy.backend.catalog.controller.request.CreateProductFamilyRequest
import com.pharmacy.backend.catalog.controller.request.DeactivateProductFamilyRequest
import com.pharmacy.backend.catalog.controller.request.ReplaceProductFamilyChildrenRequest
import com.pharmacy.backend.catalog.controller.request.UpdateProductFamilyRequest
import com.pharmacy.backend.catalog.controller.response.ProductFamilyResponse
import com.pharmacy.backend.catalog.facade.ProductFamilyFacade
import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import io.swagger.v3.oas.annotations.Operation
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
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/product-families")
class ProductFamilyController(
    private val facade: ProductFamilyFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @Operation(operationId = "listProductFamilies")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) active: Boolean?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<ProductFamilyResponse>>> {
        val result = facade.list(jwtActorResolver.resolve(authentication), query, active, page, size)
        return ResponseEntity.ok(
            ApiResponse.page(
                result.items.map(ProductFamilyResponse::from),
                ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    @Operation(operationId = "createProductFamily")
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateProductFamilyRequest,
    ): ResponseEntity<ApiResponse<ProductFamilyResponse>> = ResponseEntity.status(HttpStatus.CREATED).body(
        ApiResponse.success(
            ProductFamilyResponse.from(
                facade.create(
                    jwtActorResolver.resolve(authentication),
                    request.familyCode,
                    request.name,
                    request.categoryId,
                    request.displayOrder,
                    request.memo,
                    request.active,
                    request.products.map { it.productId to it.displayOrder },
                ),
            ),
        ),
    )

    @Operation(operationId = "getProductFamily")
    @GetMapping("/{familyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun get(authentication: JwtAuthenticationToken, @PathVariable familyId: UUID) = ResponseEntity.ok(
        ApiResponse.success(ProductFamilyResponse.from(facade.get(jwtActorResolver.resolve(authentication), familyId))),
    )

    @Operation(operationId = "updateProductFamily")
    @PatchMapping("/{familyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable familyId: UUID,
        @Valid @RequestBody request: UpdateProductFamilyRequest,
    ) = ResponseEntity.ok(
        ApiResponse.success(
            ProductFamilyResponse.from(
                facade.update(
                    jwtActorResolver.resolve(authentication), familyId, request.familyCode, request.name,
                    request.categoryId, request.displayOrder, request.memo, request.entityVersion, request.changeReason,
                ),
            ),
        ),
    )

    @Operation(operationId = "replaceProductFamilyProducts")
    @PutMapping("/{familyId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun replaceProducts(
        authentication: JwtAuthenticationToken,
        @PathVariable familyId: UUID,
        @Valid @RequestBody request: ReplaceProductFamilyChildrenRequest,
    ) = ResponseEntity.ok(
        ApiResponse.success(
            ProductFamilyResponse.from(
                facade.replaceChildren(
                    jwtActorResolver.resolve(authentication), familyId,
                    request.products.map { it.productId to it.displayOrder },
                    request.entityVersion, request.changeReason,
                ),
            ),
        ),
    )

    @Operation(operationId = "deactivateProductFamily")
    @PostMapping("/{familyId}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun deactivate(
        authentication: JwtAuthenticationToken,
        @PathVariable familyId: UUID,
        @Valid @RequestBody request: DeactivateProductFamilyRequest,
    ) = ResponseEntity.ok(
        ApiResponse.success(
            ProductFamilyResponse.from(
                facade.deactivate(
                    jwtActorResolver.resolve(authentication), familyId, request.entityVersion, request.changeReason,
                ),
            ),
        ),
    )
}
