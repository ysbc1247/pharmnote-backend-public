package com.pharmacy.backend.catalog.controller

import com.pharmacy.backend.catalog.controller.request.DeleteCatalogRequest
import com.pharmacy.backend.catalog.controller.response.CatalogDeletionPreviewResponse
import com.pharmacy.backend.catalog.controller.response.CatalogDeletionResultResponse
import com.pharmacy.backend.catalog.dto.DeleteCatalogCommandDto
import com.pharmacy.backend.catalog.facade.CatalogDeletionFacade
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/products")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
class CatalogDeletionController(private val facade: CatalogDeletionFacade, private val actors: JwtActorResolver) {
    @Operation(operationId="getCatalogDeletionPreview")
    @GetMapping("/{productId}/deletion-preview")
    fun preview(authentication: JwtAuthenticationToken,@PathVariable productId: UUID,
        @RequestParam(required=false) @Size(max=100) variantIds: List<UUID>?,
        @RequestParam(defaultValue="true") includeProduct: Boolean,
    ): ResponseEntity<ApiResponse<CatalogDeletionPreviewResponse>> = ResponseEntity.ok(
        ApiResponse.success(CatalogDeletionPreviewResponse.from(facade.preview(actors.resolve(authentication),productId,variantIds.orEmpty(),includeProduct))))

    @Operation(operationId="deleteUnusedProduct")
    @DeleteMapping("/{productId}")
    fun deleteProduct(authentication: JwtAuthenticationToken,@PathVariable productId: UUID,
        @RequestHeader("If-Match") @NotBlank @Size(max=66) previewVersion: String,
        @RequestHeader("Idempotency-Key") @NotBlank @Size(max=100) idempotencyKey: String,
        @Valid @RequestBody request: DeleteCatalogRequest,
    ): ResponseEntity<ApiResponse<CatalogDeletionResultResponse>> = ResponseEntity.ok(ApiResponse.success(
        CatalogDeletionResultResponse.from(facade.delete(DeleteCatalogCommandDto(actors.resolve(authentication),productId,null,previewVersion,idempotencyKey,request.changeReason)))))

    @Operation(operationId="deleteUnusedProductVariant")
    @DeleteMapping("/{productId}/variants/{variantId}")
    fun deleteVariant(authentication: JwtAuthenticationToken,@PathVariable productId: UUID,@PathVariable variantId: UUID,
        @RequestHeader("If-Match") @NotBlank @Size(max=66) previewVersion: String,
        @RequestHeader("Idempotency-Key") @NotBlank @Size(max=100) idempotencyKey: String,
        @Valid @RequestBody request: DeleteCatalogRequest,
    ): ResponseEntity<ApiResponse<CatalogDeletionResultResponse>> = ResponseEntity.ok(ApiResponse.success(
        CatalogDeletionResultResponse.from(facade.delete(DeleteCatalogCommandDto(actors.resolve(authentication),productId,variantId,previewVersion,idempotencyKey,request.changeReason)))))
}
