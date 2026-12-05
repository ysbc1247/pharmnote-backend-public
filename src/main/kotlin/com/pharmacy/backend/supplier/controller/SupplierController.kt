package com.pharmacy.backend.supplier.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.supplier.controller.request.CreateSupplierProductPriceRequest
import com.pharmacy.backend.supplier.controller.request.CreateSupplierRequest
import com.pharmacy.backend.supplier.controller.request.CreateSupplierProductRequest
import com.pharmacy.backend.supplier.controller.request.ChangeSupplierCapabilityRequest
import com.pharmacy.backend.supplier.controller.request.ChangeSupplierPurchaseCapabilitiesRequest
import com.pharmacy.backend.supplier.controller.request.ChangeSupplierStatusRequest
import com.pharmacy.backend.supplier.controller.request.AuditedSupplierActionRequest
import com.pharmacy.backend.supplier.controller.request.UpdateFutureSupplierProductPriceRequest
import com.pharmacy.backend.supplier.controller.request.UpdateSupplierRequest
import com.pharmacy.backend.supplier.controller.request.UpsertSupplierProductRequest
import com.pharmacy.backend.supplier.controller.response.SupplierProductMappingResponse
import com.pharmacy.backend.supplier.controller.response.SupplierProductPriceResponse
import com.pharmacy.backend.supplier.controller.response.SupplierResponse
import com.pharmacy.backend.supplier.dto.CreateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.CreateSupplierProductPriceCommandDto
import com.pharmacy.backend.supplier.dto.UpdateSupplierCommandDto
import com.pharmacy.backend.supplier.dto.UpsertSupplierProductCommandDto
import com.pharmacy.backend.supplier.facade.SupplierFacade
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
@RequestMapping("/api/v1/suppliers")
class SupplierController(
    private val supplierFacade: SupplierFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @Operation(operationId = "listAdminSuppliers")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "false") courierDirectOnly: Boolean,
    ): ResponseEntity<ApiResponse<List<SupplierResponse>>> {
        val result = supplierFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = search),
            courierDirectOnly = courierDirectOnly,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(SupplierResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @Operation(operationId = "getAdminSupplier")
    @GetMapping("/{supplierId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
    ): ResponseEntity<ApiResponse<SupplierResponse>> {
        val supplier = supplierFacade.get(
            jwtActorResolver.resolve(authentication),
            supplierId,
        )
        return ResponseEntity.ok(ApiResponse.success(SupplierResponse.from(supplier)))
    }

    @Operation(operationId = "createAdminSupplier")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateSupplierRequest,
    ): ResponseEntity<ApiResponse<SupplierResponse>> {
        val supplier = supplierFacade.create(
            CreateSupplierCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                code = request.code,
                name = request.name,
                businessRegistrationNumber = request.businessRegistrationNumber,
                contactName = request.contactName,
                phone = request.phone,
                email = request.email,
                address = request.address,
                courierDirectEnabled = request.courierDirectEnabled,
                notes = request.notes,
                supplierUserId = request.supplierUserId,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(SupplierResponse.from(supplier)))
    }

    @Operation(operationId = "updateAdminSupplier")
    @PutMapping("/{supplierId}")
    @PreAuthorize("hasRole('ADMIN')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @Valid @RequestBody request: UpdateSupplierRequest,
    ): ResponseEntity<ApiResponse<SupplierResponse>> {
        val supplier = supplierFacade.update(
            UpdateSupplierCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplierId = supplierId,
                name = request.name,
                businessRegistrationNumber = request.businessRegistrationNumber,
                contactName = request.contactName,
                phone = request.phone,
                email = request.email,
                address = request.address,
                courierDirectEnabled = request.courierDirectEnabled,
                notes = request.notes,
                supplierUserId = request.supplierUserId,
                status = request.status,
                versionToken = request.versionToken,
                changeReason = request.changeReason,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(SupplierResponse.from(supplier)))
    }

    @Operation(operationId = "changeSupplierStatus")
    @PutMapping("/{supplierId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    fun changeStatus(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @Valid @RequestBody request: ChangeSupplierStatusRequest,
    ): ResponseEntity<ApiResponse<SupplierResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierResponse.from(
                supplierFacade.changeStatus(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    request.status,
                    request.versionToken,
                    request.changeReason,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeSupplierCourierCapability")
    @PutMapping("/{supplierId}/courier-capability")
    @PreAuthorize("hasRole('ADMIN')")
    fun changeCourierCapability(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @Valid @RequestBody request: ChangeSupplierCapabilityRequest,
    ): ResponseEntity<ApiResponse<SupplierResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierResponse.from(
                supplierFacade.changeCourierCapability(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    request.enabled,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeSupplierWarehouseReceiptCapability")
    @PutMapping("/{supplierId}/warehouse-receipt-capability")
    @PreAuthorize("hasRole('ADMIN')")
    fun changeWarehouseReceiptCapability(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @Valid @RequestBody request: ChangeSupplierCapabilityRequest,
    ): ResponseEntity<ApiResponse<SupplierResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierResponse.from(
                supplierFacade.changeWarehouseReceiptCapability(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    request.enabled,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeSupplierPurchaseCapabilities")
    @PutMapping("/{supplierId}/purchase-capabilities")
    @PreAuthorize("hasRole('ADMIN')")
    fun changePurchaseCapabilities(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @Valid @RequestBody request: ChangeSupplierPurchaseCapabilitiesRequest,
    ): ResponseEntity<ApiResponse<SupplierResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierResponse.from(
                supplierFacade.changePurchaseCapabilities(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    request.supplierRequestEnabled,
                    request.directPurchaseEnabled,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "listSupplierProducts")
    @GetMapping("/{supplierId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listProducts(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
    ): ResponseEntity<ApiResponse<List<SupplierProductMappingResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            supplierFacade.listProducts(
                jwtActorResolver.resolve(authentication),
                supplierId,
            ).map(SupplierProductMappingResponse::from),
        ),
    )

    @Operation(operationId = "getSupplierProduct")
    @GetMapping("/{supplierId}/products/{mappingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
    ): ResponseEntity<ApiResponse<SupplierProductMappingResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierProductMappingResponse.from(
                supplierFacade.getProduct(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    mappingId,
                ),
            ),
        ),
    )

    @Operation(operationId = "createSupplierProduct")
    @PostMapping("/{supplierId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun createProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @Valid @RequestBody request: CreateSupplierProductRequest,
    ): ResponseEntity<ApiResponse<SupplierProductMappingResponse>> {
        val mapping = supplierFacade.createProduct(
            UpsertSupplierProductCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplierId = supplierId,
                productId = request.productId,
                supplierProductCode = request.supplierProductCode,
                supplierProductName = request.supplierProductName,
                courierDirectEnabled = request.courierDirectEnabled,
                status = "active",
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(SupplierProductMappingResponse.from(mapping)))
    }

    @Operation(operationId = "updateSupplierProduct")
    @PutMapping("/{supplierId}/products/{mappingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun updateProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @Valid @RequestBody request: UpsertSupplierProductRequest,
    ): ResponseEntity<ApiResponse<SupplierProductMappingResponse>> {
        val mapping = supplierFacade.updateProduct(
            actor = jwtActorResolver.resolve(authentication),
            supplierId = supplierId,
            mappingId = mappingId,
            supplierProductCode = request.supplierProductCode,
            supplierProductName = request.supplierProductName,
            courierDirectEnabled = request.courierDirectEnabled,
            status = request.status,
            versionToken = request.versionToken,
            changeReason = request.changeReason,
        )
        return ResponseEntity.ok(
            ApiResponse.success(SupplierProductMappingResponse.from(mapping)),
        )
    }

    @Operation(operationId = "reactivateSupplierProduct")
    @PostMapping("/{supplierId}/products/{mappingId}/reactivation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun reactivateProduct(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @Valid @RequestBody request: AuditedSupplierActionRequest,
    ): ResponseEntity<ApiResponse<SupplierProductMappingResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierProductMappingResponse.from(
                supplierFacade.reactivateProduct(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    mappingId,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeSupplierProductCourierEligibility")
    @PutMapping("/{supplierId}/products/{mappingId}/courier-eligibility")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun changeProductCourierEligibility(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @Valid @RequestBody request: ChangeSupplierCapabilityRequest,
    ): ResponseEntity<ApiResponse<SupplierProductMappingResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierProductMappingResponse.from(
                supplierFacade.changeProductCourierEligibility(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    mappingId,
                    request.enabled,
                    request.changeReason,
                    request.versionToken,
                ),
            ),
        ),
    )

    @Operation(operationId = "listSupplierProductPriceHistory")
    @GetMapping("/{supplierId}/products/{mappingId}/prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun listPrices(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
    ): ResponseEntity<ApiResponse<List<SupplierProductPriceResponse>>> {
        val prices = supplierFacade.listPrices(
            actor = jwtActorResolver.resolve(authentication),
            supplierId = supplierId,
            mappingId = mappingId,
        )
        return ResponseEntity.ok(
            ApiResponse.success(prices.map(SupplierProductPriceResponse::from)),
        )
    }

    @Operation(operationId = "getCurrentSupplierProductPrice")
    @GetMapping("/{supplierId}/products/{mappingId}/prices/current")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getCurrentPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
    ): ResponseEntity<ApiResponse<SupplierProductPriceResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierProductPriceResponse.from(
                supplierFacade.getCurrentPrice(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    mappingId,
                ),
            ),
        ),
    )

    @Operation(operationId = "getSupplierProductPrice")
    @GetMapping("/{supplierId}/products/{mappingId}/prices/{priceId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun getPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @PathVariable priceId: UUID,
    ): ResponseEntity<ApiResponse<SupplierProductPriceResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierProductPriceResponse.from(
                supplierFacade.getPrice(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    mappingId,
                    priceId,
                ),
            ),
        ),
    )

    @Operation(operationId = "changeSupplierProductPrice")
    @PostMapping("/{supplierId}/products/{mappingId}/prices")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun createPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @Valid @RequestBody request: CreateSupplierProductPriceRequest,
    ): ResponseEntity<ApiResponse<SupplierProductPriceResponse>> {
        val price = supplierFacade.changePrice(
            CreateSupplierProductPriceCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplierId = supplierId,
                mappingId = mappingId,
                purchaseBaseUnitPrice = request.purchaseBaseUnitPrice,
                effectiveFrom = request.effectiveFrom,
                effectiveTo = request.effectiveTo,
                changeReason = request.changeReason,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(SupplierProductPriceResponse.from(price)))
    }

    @Operation(operationId = "scheduleSupplierProductPrice")
    @PostMapping("/{supplierId}/products/{mappingId}/prices/schedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun schedulePrice(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @Valid @RequestBody request: CreateSupplierProductPriceRequest,
    ): ResponseEntity<ApiResponse<SupplierProductPriceResponse>> {
        val price = supplierFacade.schedulePrice(
            CreateSupplierProductPriceCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplierId = supplierId,
                mappingId = mappingId,
                purchaseBaseUnitPrice = request.purchaseBaseUnitPrice,
                effectiveFrom = request.effectiveFrom,
                effectiveTo = request.effectiveTo,
                changeReason = request.changeReason,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(SupplierProductPriceResponse.from(price)))
    }

    @Operation(operationId = "updateFutureSupplierProductPrice")
    @PutMapping("/{supplierId}/products/{mappingId}/prices/{priceId}/future")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun updateFuturePrice(
        authentication: JwtAuthenticationToken,
        @PathVariable supplierId: UUID,
        @PathVariable mappingId: UUID,
        @PathVariable priceId: UUID,
        @Valid @RequestBody request: UpdateFutureSupplierProductPriceRequest,
    ): ResponseEntity<ApiResponse<SupplierProductPriceResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            SupplierProductPriceResponse.from(
                supplierFacade.updateFuturePrice(
                    jwtActorResolver.resolve(authentication),
                    supplierId,
                    mappingId,
                    priceId,
                    request.purchaseBaseUnitPrice,
                    request.effectiveFrom,
                    request.changeReason,
                ),
            ),
        ),
    )
}
