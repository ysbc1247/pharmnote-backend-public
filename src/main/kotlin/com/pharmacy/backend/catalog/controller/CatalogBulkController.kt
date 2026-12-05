package com.pharmacy.backend.catalog.controller

import com.pharmacy.backend.catalog.controller.request.BulkCatalogFamilyRequest
import com.pharmacy.backend.catalog.controller.request.BulkCatalogPackUnitRequest
import com.pharmacy.backend.catalog.controller.request.BulkCatalogProductRequest
import com.pharmacy.backend.catalog.controller.request.BulkCatalogVariantRequest
import com.pharmacy.backend.catalog.controller.request.BulkCreateCatalogRequest
import com.pharmacy.backend.catalog.controller.response.BulkCatalogCreateResponse
import com.pharmacy.backend.catalog.dto.BulkCatalogFamilyCommandDto
import com.pharmacy.backend.catalog.dto.BulkCatalogPackUnitCommandDto
import com.pharmacy.backend.catalog.dto.BulkCatalogProductCommandDto
import com.pharmacy.backend.catalog.dto.BulkCatalogVariantCommandDto
import com.pharmacy.backend.catalog.dto.BulkCreateCatalogCommandDto
import com.pharmacy.backend.catalog.facade.CatalogBulkFacade
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/products")
class CatalogBulkController(
    private val catalogBulkFacade: CatalogBulkFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @Operation(operationId = "bulkCreateAdminCatalog")
    @PostMapping("/bulk")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: BulkCreateCatalogRequest,
    ): ResponseEntity<ApiResponse<BulkCatalogCreateResponse>> {
        val result = catalogBulkFacade.create(
            BulkCreateCatalogCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                changeReason = request.changeReason,
                families = request.families.map(BulkCatalogFamilyRequest::toCommand),
                independentProducts = request.independentProducts.map(BulkCatalogProductRequest::toCommand),
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(BulkCatalogCreateResponse.from(result)))
    }
}

private fun BulkCatalogFamilyRequest.toCommand() = BulkCatalogFamilyCommandDto(
    clientKey = clientKey,
    familyCode = familyCode,
    name = name,
    categoryId = categoryId,
    displayOrder = displayOrder,
    memo = memo,
    active = active,
    products = products.map(BulkCatalogProductRequest::toCommand),
)

private fun BulkCatalogProductRequest.toCommand() = BulkCatalogProductCommandDto(
    clientKey = clientKey,
    code = code,
    name = name,
    productNameAbbr = productNameAbbr,
    categoryId = requireNotNull(categoryId),
    defaultSalePrice = defaultSalePrice,
    activate = activate,
    variants = variants.map(BulkCatalogVariantRequest::toCommand),
    existingFamilyId = existingFamilyId,
    dispatchUnitPrice = dispatchUnitPrice,
    recommendedRetailUnitPrice = recommendedRetailUnitPrice,
)

private fun BulkCatalogVariantRequest.toCommand() = BulkCatalogVariantCommandDto(
    sku = sku,
    variantCode = variantCode,
    variantName = variantName,
    displayName = displayName,
    specificationText = specificationText,
    barcode = barcode,
    baseUnit = baseUnit,
    salesIncrementQuantity = salesIncrementQuantity,
    packUnits = packUnits.map(BulkCatalogPackUnitRequest::toCommand),
    sizeOption = sizeOption,
)

private fun BulkCatalogPackUnitRequest.toCommand() = BulkCatalogPackUnitCommandDto(
    name = name,
    conversionQuantity = conversionQuantity,
    defaultPurchase = defaultPurchase,
    purchaseEnabled = purchaseEnabled,
)
