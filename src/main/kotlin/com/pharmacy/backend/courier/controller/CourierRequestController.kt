package com.pharmacy.backend.courier.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.courier.controller.request.CreateCourierRequestRequest
import com.pharmacy.backend.courier.controller.request.CancelCourierRequestRequest
import com.pharmacy.backend.courier.controller.request.UpdateCourierRequestRequest
import com.pharmacy.backend.courier.controller.request.CompleteCourierRequestRequest
import com.pharmacy.backend.courier.controller.response.CourierRequestResponse
import com.pharmacy.backend.courier.controller.response.CourierStatementResponse
import com.pharmacy.backend.courier.controller.response.CourierUnshippedLineResponse
import com.pharmacy.backend.courier.dto.CancelCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CourierRequestLineCommandDto
import com.pharmacy.backend.courier.dto.CreateCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.UpdateCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CompleteCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CompleteCourierRequestLineCommandDto
import com.pharmacy.backend.courier.controller.response.CourierCompletionResponse
import com.pharmacy.backend.courier.facade.CourierFacade
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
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
@RequestMapping("/api/v1/courier-requests")
class CourierRequestController(
    private val courierFacade: CourierFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @PostMapping
    @PreAuthorize("hasRole('SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateCourierRequestRequest,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> {
        val result = courierFacade.create(
            CreateCourierRequestCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = request.accountId,
                fulfillmentSourceType = request.fulfillmentSourceType,
                supplierId = request.supplierId,
                fulfillmentStockLocationId = request.fulfillmentStockLocationId,
                lines = request.lines.map {
                    CourierRequestLineCommandDto(
                        productVariantId = it.productVariantId,
                        supplierProductMappingId = it.supplierProductMappingId,
                        requestedQuantity = it.requestedQuantity,
                        saleUnitPrice = it.saleUnitPrice,
                        priceChangeReason = it.priceChangeReason,
                        sourceOrderRequestId = it.sourceOrderRequestId,
                    )
                },
                note = request.note,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(CourierRequestResponse.from(result)))
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) accountId: UUID?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<CourierRequestResponse>>> {
        val result = courierFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = null),
            accountId = accountId,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(CourierRequestResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/unshipped")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun unshipped(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<CourierUnshippedLineResponse>>> {
        val result = courierFacade.unshipped(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(CourierUnshippedLineResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/{requestId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> =
        ResponseEntity.ok(
            ApiResponse.success(
                CourierRequestResponse.from(
                    courierFacade.get(
                        actor = jwtActorResolver.resolve(authentication),
                        requestId = requestId,
                    ),
                ),
            ),
        )

    @PutMapping("/{requestId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: UpdateCourierRequestRequest,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> {
        val result = courierFacade.update(
            UpdateCourierRequestCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                courierRequestId = requestId,
                lines = request.lines.map {
                    CourierRequestLineCommandDto(
                        productVariantId = it.productVariantId,
                        supplierProductMappingId = it.supplierProductMappingId,
                        requestedQuantity = it.requestedQuantity,
                        saleUnitPrice = it.saleUnitPrice,
                        priceChangeReason = it.priceChangeReason,
                        sourceOrderRequestId = it.sourceOrderRequestId,
                    )
                },
                note = request.note,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(CourierRequestResponse.from(result)))
    }

    @PostMapping("/{requestId}/cancellation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun cancel(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: CancelCourierRequestRequest,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.cancel(
                    CancelCourierRequestCommandDto(
                        actor = jwtActorResolver.resolve(authentication),
                        courierRequestId = requestId,
                        reason = request.reason,
                    ),
                ),
            ),
        ),
    )

    @GetMapping("/{requestId}/statement")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun statement(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<CourierStatementResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierStatementResponse.from(
                courierFacade.statement(
                    actor = jwtActorResolver.resolve(authentication),
                    requestId = requestId,
                ),
            ),
        ),
    )

    @PostMapping("/{requestId}/central-review")
    @PreAuthorize("hasRole('ADMIN')")
    fun startCentralReview(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.startCentralReview(jwtActorResolver.resolve(authentication), requestId),
            ),
        ),
    )

    @PostMapping("/{requestId}/central-revision-request")
    @PreAuthorize("hasRole('ADMIN')")
    fun requestCentralRevision(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: CancelCourierRequestRequest,
    ): ResponseEntity<ApiResponse<CourierRequestResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            CourierRequestResponse.from(
                courierFacade.requestCentralRevision(
                    jwtActorResolver.resolve(authentication),
                    requestId,
                    request.reason,
                ),
            ),
        ),
    )

    @PostMapping("/{requestId}/central-completion")
    @PreAuthorize("hasRole('ADMIN')")
    fun completeCentral(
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

    @GetMapping("/{requestId}/trade-statements/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun previewTradeStatements(authentication: JwtAuthenticationToken, @PathVariable requestId: UUID):
        ResponseEntity<ApiResponse<List<PurchaseStatementDto>>> = ResponseEntity.ok(
            ApiResponse.success(courierFacade.previewTradeStatements(jwtActorResolver.resolve(authentication), requestId)))

    @GetMapping("/{requestId}/trade-statements")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
    fun tradeStatements(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<List<PurchaseStatementDto>>> = ResponseEntity.ok(
        ApiResponse.success(
            courierFacade.tradeStatements(
                actor = jwtActorResolver.resolve(authentication),
                requestId = requestId,
            ),
        ),
    )
}
