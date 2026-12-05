package com.pharmacy.backend.courier.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.courier.controller.request.CompleteCourierRequestRequest
import com.pharmacy.backend.courier.controller.request.CancelCourierRequestRequest
import com.pharmacy.backend.courier.controller.request.AdjustCourierPurchasePriceRequest
import com.pharmacy.backend.courier.controller.response.CourierCompletionResponse
import com.pharmacy.backend.courier.controller.response.CourierRequestResponse
import com.pharmacy.backend.courier.dto.CompleteCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CompleteCourierRequestLineCommandDto
import com.pharmacy.backend.courier.facade.CourierFacade
import jakarta.validation.Valid
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/supplier/courier-requests")
class SupplierCourierController(
    private val courierFacade: CourierFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @PostMapping("/{requestId}/review")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun review(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.startSupplierReview(
                    jwtActorResolver.resolve(authentication),
                    requestId,
                ),
            ),
        ),
    )

    @PostMapping("/{requestId}/revision-request")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun requestRevision(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: CancelCourierRequestRequest,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.requestRevision(
                    jwtActorResolver.resolve(authentication),
                    requestId,
                    request.reason,
                ),
            ),
        ),
    )

    @PostMapping("/{requestId}/purchase-price-adjustment")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun adjustPurchasePrice(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: AdjustCourierPurchasePriceRequest,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.adjustPurchasePrice(
                    actor = jwtActorResolver.resolve(authentication),
                    requestId = requestId,
                    detailId = request.courierRequestDetailId,
                    adjustedPrice = request.adjustedPurchaseBaseUnitPrice,
                    reason = request.reason,
                    idempotencyKey = request.idempotencyKey,
                ),
            ),
        ),
    )

    @PostMapping("/{requestId}/completion")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun complete(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: CompleteCourierRequestRequest,
    ): ResponseEntity<ApiResponse<CourierCompletionResponse>> {
        val result = courierFacade.complete(
            CompleteCourierRequestCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                courierRequestId = requestId,
                lines = request.lines.map {
                    CompleteCourierRequestLineCommandDto(
                        courierRequestDetailId = it.courierRequestDetailId,
                        shippedQuantity = it.shippedQuantity,
                        shortageQuantity = it.shortageQuantity,
                    )
                },
                supplierStatementNumber = request.supplierStatementNumber,
                note = request.note,
                idempotencyKey = request.idempotencyKey,
                shippingFee = request.shippingFee,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(CourierCompletionResponse.from(result)))
    }
}
