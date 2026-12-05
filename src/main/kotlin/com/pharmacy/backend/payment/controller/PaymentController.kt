package com.pharmacy.backend.payment.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.payment.controller.request.CreatePaymentRequest
import com.pharmacy.backend.payment.controller.request.ReversePaymentRequest
import com.pharmacy.backend.payment.controller.response.PaymentResponse
import com.pharmacy.backend.payment.dto.CreatePaymentCommandDto
import com.pharmacy.backend.payment.dto.ReversePaymentCommandDto
import com.pharmacy.backend.payment.facade.PaymentFacade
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
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/payments")
class PaymentController(
    private val paymentFacade: PaymentFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping("/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun history(
        authentication: JwtAuthenticationToken,
        @RequestParam fromDate: java.time.LocalDate,
        @RequestParam toDate: java.time.LocalDate,
        @RequestParam(defaultValue = "all") channel: String,
        @RequestParam(required = false) accountId: UUID?,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "all") sourceType: String,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) limit: Int,
    ): ResponseEntity<ApiResponse<com.pharmacy.backend.payment.controller.response.PaymentHistoryResponse>> = ResponseEntity.ok(
        ApiResponse.success(com.pharmacy.backend.payment.controller.response.PaymentHistoryResponse.from(
            paymentFacade.history(jwtActorResolver.resolve(authentication),
                com.pharmacy.backend.payment.dto.PaymentHistoryQueryDto(fromDate, toDate, channel, accountId, search, sourceType, cursor, limit)),
        )),
    )

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<PaymentResponse>>> {
        val result = paymentFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            accountId = accountId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(PaymentResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreatePaymentRequest,
    ): ResponseEntity<ApiResponse<PaymentResponse>> {
        val payment = paymentFacade.create(
            CreatePaymentCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = request.accountId,
                salesTransactionId = request.salesTransactionId,
                paymentMethod = request.paymentMethod,
                amount = request.amount,
                paidAt = request.paidAt,
                reference = request.reference,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(PaymentResponse.from(payment)))
    }

    @PostMapping("/{paymentId}/reversal")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun reverse(
        authentication: JwtAuthenticationToken,
        @PathVariable paymentId: UUID,
        @Valid @RequestBody request: ReversePaymentRequest,
    ): ResponseEntity<ApiResponse<PaymentResponse>> {
        val payment = paymentFacade.reverse(
            ReversePaymentCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                paymentId = paymentId,
                reason = request.reason,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(PaymentResponse.from(payment)))
    }
}
