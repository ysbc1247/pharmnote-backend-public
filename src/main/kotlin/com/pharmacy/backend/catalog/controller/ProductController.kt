package com.pharmacy.backend.catalog.controller

import com.pharmacy.backend.audit.facade.AuditQueryFacade
import com.pharmacy.backend.audit.dto.AuditHistoryQueryDto
import com.pharmacy.backend.audit.dto.AuditHistoryPageDto
import java.time.LocalDate
import com.pharmacy.backend.catalog.controller.request.CreatePackUnitRequest
import com.pharmacy.backend.catalog.controller.request.CreateProductPriceRequest
import com.pharmacy.backend.catalog.controller.request.CreateProductPricePeriodRequest
import com.pharmacy.backend.catalog.controller.request.CreateProductRequest
import com.pharmacy.backend.catalog.controller.request.CreateProductVariantRequest
import com.pharmacy.backend.catalog.controller.request.ChangeCatalogStatusRequest
import com.pharmacy.backend.catalog.controller.request.ChangePackUnitConversionRequest
import com.pharmacy.backend.catalog.controller.request.PreviewPackUnitChangeRequest
import com.pharmacy.backend.catalog.controller.request.UpdateFutureProductPriceRequest
import com.pharmacy.backend.catalog.controller.request.UpdateProductRequest
import com.pharmacy.backend.catalog.controller.request.UpdateProductVariantRequest
import com.pharmacy.backend.catalog.controller.request.UpdatePackUnitRequest
import com.pharmacy.backend.catalog.controller.response.PackUnitResponse
import com.pharmacy.backend.catalog.controller.response.ProductPriceResponse
import com.pharmacy.backend.catalog.controller.response.ProductPricePeriodResponse
import com.pharmacy.backend.catalog.controller.response.ProductResponse
import com.pharmacy.backend.catalog.controller.response.ProductDisplayItemResponse
import com.pharmacy.backend.catalog.controller.response.ProductVariantResponse
import com.pharmacy.backend.catalog.controller.response.ProductActivationPreviewResponse
import com.pharmacy.backend.catalog.controller.response.PackUnitChangePreviewResponse
import com.pharmacy.backend.catalog.dto.CreatePackUnitCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPriceCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductPricePeriodCommandDto
import com.pharmacy.backend.catalog.dto.CreateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.UpdateProductCommandDto
import com.pharmacy.backend.catalog.dto.UpdateProductVariantCommandDto
import com.pharmacy.backend.catalog.dto.UpdatePackUnitCommandDto
import com.pharmacy.backend.catalog.facade.ProductFacade
import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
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
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/products")
class ProductController(
    private val productFacade: ProductFacade,
    private val auditQueryFacade: AuditQueryFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @Operation(operationId = "searchProductDisplayItems")
    @GetMapping("/search-display")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun searchDisplay(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) query: String?,
        @RequestParam(defaultValue = "40") @Min(1) @Max(100) size: Int,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
    ): ResponseEntity<ApiResponse<List<ProductDisplayItemResponse>>> {
        val result = productFacade.searchDisplay(jwtActorResolver.resolve(authentication), query, size, page)
        return ResponseEntity.ok(
            ApiResponse.page(
                result.items.map(ProductDisplayItemResponse::from),
                ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    @Operation(operationId = "listAdminProducts")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
        @RequestParam(required = false) search: String?,
    ): ResponseEntity<ApiResponse<List<ProductResponse>>> {
        val result = productFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = search),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(ProductResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @Operation(operationId = "getAdminProduct")
    @GetMapping("/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
    ): ResponseEntity<ApiResponse<ProductResponse>> {
        val product = productFacade.get(jwtActorResolver.resolve(authentication), productId)
        return ResponseEntity.ok(ApiResponse.success(ProductResponse.from(product)))
    }

    @Operation(operationId = "listProductAuditHistory")
    @GetMapping("/{productId}/audit-events")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun auditHistory(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @RequestParam(required=false) from: LocalDate?,
        @RequestParam(required=false) to: LocalDate?,
        @RequestParam(required=false) cursor: String?,
        @RequestParam(defaultValue="20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<AuditHistoryPageDto>> = ResponseEntity.ok(ApiResponse.success(
        auditQueryFacade.listProduct(jwtActorResolver.resolve(authentication),productId,AuditHistoryQueryDto(from,to,size,cursor)),
    ))

    @Operation(operationId = "createAdminProduct")
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateProductRequest,
    ): ResponseEntity<ApiResponse<ProductResponse>> {
        val product = productFacade.create(
            CreateProductCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                code = request.code,
                name = request.name,
                productNameAbbr = request.productNameAbbr,
                categoryId = requireNotNull(request.categoryId),
                productFamilyId = request.productFamilyId,
                familyDisplayOrder = request.familyDisplayOrder,
                defaultSalePrice = request.defaultSalePrice,
                priceChangeReason = request.priceChangeReason,
                baseUnitCode = request.baseUnitCode,
                memo = request.memo,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(ProductResponse.from(product)))
    }

    @Operation(operationId = "updateAdminProduct")
    @PutMapping("/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: UpdateProductRequest,
    ): ResponseEntity<ApiResponse<ProductResponse>> {
        val product = productFacade.update(
            UpdateProductCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                code = request.code,
                name = request.name,
                productNameAbbr = request.productNameAbbr,
                manufacturerName = request.manufacturerName,
                categoryId = requireNotNull(request.categoryId),
                productFamilyId = request.productFamilyId,
                familyDisplayOrder = request.familyDisplayOrder,
                taxType = request.taxType,
                status = request.status,
                versionToken = request.versionToken,
                changeReason = request.changeReason,
                memo = request.memo,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(ProductResponse.from(product)))
    }

    @Operation(operationId = "previewProductActivation")
    @GetMapping("/{productId}/activation/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun previewActivation(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @RequestParam status: String,
    ): ResponseEntity<ApiResponse<ProductActivationPreviewResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductActivationPreviewResponse.from(
                productFacade.previewActivation(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    status,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeProductActivation")
    @PutMapping("/{productId}/activation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun changeActivation(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: ChangeCatalogStatusRequest,
    ): ResponseEntity<ApiResponse<ProductResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductResponse.from(
                productFacade.changeActivation(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    request.status,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "listProductVariants")
    @GetMapping("/{productId}/variants")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun listVariants(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
    ): ResponseEntity<ApiResponse<List<ProductVariantResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            productFacade.listVariants(jwtActorResolver.resolve(authentication), productId)
                .map(ProductVariantResponse::from),
        ),
    )

    @Operation(operationId = "getProductVariant")
    @GetMapping("/{productId}/variants/{variantId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun getVariant(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
    ): ResponseEntity<ApiResponse<ProductVariantResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductVariantResponse.from(
                productFacade.getVariant(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    variantId,
                ),
            ),
        ),
    )

    @Operation(operationId = "createProductVariant")
    @PostMapping("/{productId}/variants")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun addVariant(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: CreateProductVariantRequest,
    ): ResponseEntity<ApiResponse<ProductVariantResponse>> {
        val variant = productFacade.addVariant(
            CreateProductVariantCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                sku = request.sku,
                variantCode = request.variantCode,
                variantName = request.variantName,
                displayName = request.displayName,
                specificationText = request.specificationText,
                barcode = request.barcode,
                baseUnit = request.baseUnit,
                salesIncrementQuantity = request.salesIncrementQuantity,
                sizeOption = request.sizeOption,
                displayOrder = request.displayOrder,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(ProductVariantResponse.from(variant)))
    }

    @Operation(operationId = "updateProductVariant")
    @PutMapping("/{productId}/variants/{variantId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun updateVariant(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @Valid @RequestBody request: UpdateProductVariantRequest,
    ): ResponseEntity<ApiResponse<ProductVariantResponse>> {
        val variant = productFacade.updateVariant(
            UpdateProductVariantCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                productVariantId = variantId,
                sku = request.sku,
                variantCode = request.variantCode,
                variantName = request.variantName,
                displayName = request.displayName,
                specificationText = request.specificationText,
                barcode = request.barcode,
                baseUnit = request.baseUnit,
                salesIncrementQuantity = request.salesIncrementQuantity,
                status = request.status,
                versionToken = request.versionToken,
                changeReason = request.changeReason,
                sizeOption = request.sizeOption,
                displayOrder = request.displayOrder,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(ProductVariantResponse.from(variant)))
    }

    @Operation(operationId = "changeProductVariantStatus")
    @PutMapping("/{productId}/variants/{variantId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun changeVariantStatus(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @Valid @RequestBody request: ChangeCatalogStatusRequest,
    ): ResponseEntity<ApiResponse<ProductVariantResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductVariantResponse.from(
                productFacade.changeVariantStatus(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    variantId,
                    request.status,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "listVariantPackUnits")
    @GetMapping("/{productId}/variants/{variantId}/pack-units")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun listPackUnits(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
    ): ResponseEntity<ApiResponse<List<PackUnitResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            productFacade.listPackUnits(
                jwtActorResolver.resolve(authentication),
                productId,
                variantId,
            ).map(PackUnitResponse::from),
        ),
    )

    @Operation(operationId = "getProductPackUnit")
    @GetMapping("/{productId}/variants/{variantId}/pack-units/{packUnitId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun getPackUnit(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @PathVariable packUnitId: UUID,
    ): ResponseEntity<ApiResponse<PackUnitResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            PackUnitResponse.from(
                productFacade.getPackUnit(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    variantId,
                    packUnitId,
                ),
            ),
        ),
    )

    @Operation(operationId = "createProductPackUnit")
    @PostMapping("/{productId}/variants/{variantId}/pack-units")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun addPackUnit(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @Valid @RequestBody request: CreatePackUnitRequest,
    ): ResponseEntity<ApiResponse<PackUnitResponse>> {
        val packUnit = productFacade.addPackUnit(
            CreatePackUnitCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                productVariantId = variantId,
                name = request.name,
                conversionQuantity = request.conversionQuantity,
                defaultPurchase = request.defaultPurchase,
                unitCode = request.unitCode,
                purchaseEnabled = request.purchaseEnabled,
                displayOrder = request.displayOrder,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(PackUnitResponse.from(packUnit)))
    }

    @Operation(operationId = "updateProductPackUnit")
    @PutMapping("/{productId}/variants/{variantId}/pack-units/{packUnitId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun updatePackUnit(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @PathVariable packUnitId: UUID,
        @Valid @RequestBody request: UpdatePackUnitRequest,
    ): ResponseEntity<ApiResponse<PackUnitResponse>> {
        val packUnit = productFacade.updatePackUnit(
            UpdatePackUnitCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                productVariantId = variantId,
                packUnitId = packUnitId,
                name = request.name,
                conversionQuantity = request.conversionQuantity,
                defaultPurchase = request.defaultPurchase,
                status = request.status,
                versionToken = request.versionToken,
                changeReason = request.changeReason,
                unitCode = request.unitCode,
                purchaseEnabled = request.purchaseEnabled,
                displayOrder = request.displayOrder,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(PackUnitResponse.from(packUnit)))
    }

    @Operation(operationId = "previewPackUnitChange")
    @PostMapping("/{productId}/variants/{variantId}/pack-units/{packUnitId}/conversion/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun previewPackUnitChange(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @PathVariable packUnitId: UUID,
        @Valid @RequestBody request: PreviewPackUnitChangeRequest,
    ): ResponseEntity<ApiResponse<PackUnitChangePreviewResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            PackUnitChangePreviewResponse.from(
                productFacade.previewPackUnitChange(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    variantId,
                    packUnitId,
                    request.conversionQuantity,
                ),
            ),
        ),
    )

    @Operation(operationId = "changePackUnitConversion")
    @PutMapping("/{productId}/variants/{variantId}/pack-units/{packUnitId}/conversion")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun changePackUnitConversion(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable variantId: UUID,
        @PathVariable packUnitId: UUID,
        @Valid @RequestBody request: ChangePackUnitConversionRequest,
    ): ResponseEntity<ApiResponse<PackUnitResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            PackUnitResponse.from(
                productFacade.changePackUnitConversion(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    variantId,
                    packUnitId,
                    request.conversionQuantity,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "listProductPriceHistory")
    @GetMapping("/{productId}/prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listPrices(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
    ): ResponseEntity<ApiResponse<List<ProductPriceResponse>>> {
        val prices = productFacade.listPrices(
            jwtActorResolver.resolve(authentication),
            productId,
        )
        return ResponseEntity.ok(
            ApiResponse.success(prices.map(ProductPriceResponse::from)),
        )
    }

    @Operation(operationId = "getCurrentProductPrice")
    @GetMapping("/{productId}/prices/current")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getCurrentPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @RequestParam(defaultValue = "default_sale") priceType: String,
    ): ResponseEntity<ApiResponse<ProductPriceResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductPriceResponse.from(
                productFacade.getCurrentPrice(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    priceType,
                ),
            ),
        ),
    )

    @Operation(operationId = "getProductPrice")
    @GetMapping("/{productId}/prices/{priceId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable priceId: UUID,
    ): ResponseEntity<ApiResponse<ProductPriceResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductPriceResponse.from(
                productFacade.getPrice(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    priceId,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeProductPrice")
    @PostMapping("/{productId}/prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun createPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: CreateProductPriceRequest,
    ): ResponseEntity<ApiResponse<ProductPriceResponse>> {
        val price = productFacade.changePrice(
            CreateProductPriceCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                unitPrice = request.unitPrice,
                priceType = request.priceType,
                effectiveFrom = request.effectiveFrom,
                effectiveTo = request.effectiveTo,
                changeReason = request.changeReason,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(ProductPriceResponse.from(price)))
    }

    @Operation(operationId = "createProductPricePeriod")
    @PostMapping("/{productId}/price-periods")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun createPricePeriod(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: CreateProductPricePeriodRequest,
    ): ResponseEntity<ApiResponse<ProductPricePeriodResponse>> {
        val period = productFacade.createPricePeriod(
            CreateProductPricePeriodCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                defaultSaleUnitPrice = request.defaultSaleUnitPrice,
                dispatchUnitPrice = request.dispatchUnitPrice,
                recommendedRetailUnitPrice = request.recommendedRetailUnitPrice,
                effectiveFrom = request.effectiveFrom,
                effectiveTo = request.effectiveTo,
                changeReason = request.changeReason,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(ProductPricePeriodResponse.from(period)))
    }

    @Operation(operationId = "scheduleProductPrice")
    @PostMapping("/{productId}/prices/schedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun schedulePrice(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @Valid @RequestBody request: CreateProductPriceRequest,
    ): ResponseEntity<ApiResponse<ProductPriceResponse>> {
        val price = productFacade.schedulePrice(
            CreateProductPriceCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                productId = productId,
                unitPrice = request.unitPrice,
                priceType = request.priceType,
                effectiveFrom = request.effectiveFrom,
                effectiveTo = request.effectiveTo,
                changeReason = request.changeReason,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(ProductPriceResponse.from(price)))
    }

    @Operation(operationId = "updateFutureProductPrice")
    @PutMapping("/{productId}/prices/{priceId}/future")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun updateFuturePrice(
        authentication: JwtAuthenticationToken,
        @PathVariable productId: UUID,
        @PathVariable priceId: UUID,
        @Valid @RequestBody request: UpdateFutureProductPriceRequest,
    ): ResponseEntity<ApiResponse<ProductPriceResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            ProductPriceResponse.from(
                productFacade.updateFuturePrice(
                    jwtActorResolver.resolve(authentication),
                    productId,
                    priceId,
                    request.unitPrice,
                    request.effectiveFrom,
                    request.changeReason,
                ),
            ),
        ),
    )
}
