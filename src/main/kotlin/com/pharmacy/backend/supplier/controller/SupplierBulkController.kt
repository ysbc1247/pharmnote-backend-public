package com.pharmacy.backend.supplier.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.supplier.controller.request.BulkCreateSuppliersRequest
import com.pharmacy.backend.supplier.controller.request.BulkSupplierProductRequest
import com.pharmacy.backend.supplier.controller.request.BulkSupplierRequest
import com.pharmacy.backend.supplier.controller.response.BulkSuppliersCreateResponse
import com.pharmacy.backend.supplier.dto.BulkCreateSuppliersCommandDto
import com.pharmacy.backend.supplier.dto.BulkSupplierCommandDto
import com.pharmacy.backend.supplier.dto.BulkSupplierProductCommandDto
import com.pharmacy.backend.supplier.facade.SupplierBulkFacade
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
@RequestMapping("/api/v1/suppliers")
class SupplierBulkController(
    private val supplierBulkFacade: SupplierBulkFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @Operation(operationId = "bulkCreateAdminSuppliers")
    @PostMapping("/bulk")
    @PreAuthorize("hasRole('ADMIN')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: BulkCreateSuppliersRequest,
    ): ResponseEntity<ApiResponse<BulkSuppliersCreateResponse>> {
        val result = supplierBulkFacade.create(
            BulkCreateSuppliersCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                changeReason = request.changeReason,
                suppliers = request.suppliers.map(BulkSupplierRequest::toCommand),
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(BulkSuppliersCreateResponse.from(result)))
    }
}

private fun BulkSupplierRequest.toCommand() = BulkSupplierCommandDto(
    clientKey = clientKey,
    code = code,
    name = name,
    businessRegistrationNumber = businessRegistrationNumber,
    contactName = contactName,
    phone = phone,
    email = email,
    address = address,
    courierDirectEnabled = courierDirectEnabled,
    notes = notes,
    supplierUserId = supplierUserId,
    products = products.map(BulkSupplierProductRequest::toCommand),
)

private fun BulkSupplierProductRequest.toCommand() = BulkSupplierProductCommandDto(
    productId = productId,
    supplierProductCode = supplierProductCode,
    supplierProductName = supplierProductName,
    courierDirectEnabled = courierDirectEnabled,
    purchaseBaseUnitPrice = purchaseBaseUnitPrice,
    priceEffectiveFrom = priceEffectiveFrom,
)
