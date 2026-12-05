package com.pharmacy.backend.sales.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.sales.controller.request.CreateSalesTransactionRequest
import com.pharmacy.backend.sales.controller.request.ReverseSalesTransactionRequest
import com.pharmacy.backend.sales.controller.response.SalesTransactionResponse
import com.pharmacy.backend.sales.dto.CreateSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.ReverseSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.SalesLineCommandDto
import com.pharmacy.backend.sales.controller.response.VehicleCourierHistoryResponse
import com.pharmacy.backend.sales.facade.SalesTransactionFacade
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
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/sales-transactions")
class SalesTransactionController(
    private val salesTransactionFacade: SalesTransactionFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping("/vehicle-courier-history")
    @PreAuthorize("hasRole('SALES_REP')")
    fun vehicleCourierHistory(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) accountId: UUID?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<VehicleCourierHistoryResponse>>> {
        val result = salesTransactionFacade.vehicleCourierHistory(
            jwtActorResolver.resolve(authentication),
            PageQueryDto(page = page, size = size, search = null),
            accountId,
        )
        return ResponseEntity.ok(ApiResponse.page(
            data = result.items.map(VehicleCourierHistoryResponse::from),
            meta = ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
        ))
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<SalesTransactionResponse>>> {
        val actor = jwtActorResolver.resolve(authentication)
        val result = salesTransactionFacade.list(
            actor = actor,
            accountId = accountId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map {
                    SalesTransactionResponse.from(
                        it,
                        actor.role == AuthorizationService.ADMIN_ROLE,
                    )
                },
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
    @PreAuthorize("hasRole('SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateSalesTransactionRequest,
    ): ResponseEntity<ApiResponse<SalesTransactionResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        val transaction = salesTransactionFacade.create(
            CreateSalesTransactionCommandDto(
                actor = actor,
                accountId = request.accountId,
                visitSessionId = request.visitSessionId,
                transactionType = request.transactionType,
                lines = request.lines.map {
                    SalesLineCommandDto(
                        productVariantId = it.productVariantId,
                        quantity = it.quantity,
                        unitPrice = it.unitPrice,
                        priceChangeReason = it.priceChangeReason,
                        originalSalesTransactionDetailId = it.originalSalesTransactionDetailId,
                        returnReasonCode = it.returnReasonCode,
                        unlinkedReturnReason = it.unlinkedReturnReason,
                    )
                },
                discountAmount = request.discountAmount,
                signatureStorageKey = request.signatureStorageKey,
                signatureSha256 = request.signatureSha256,
                transactionAt = request.transactionAt,
                note = request.note,
                idempotencyKey = request.idempotencyKey,
                salesChannel = request.salesChannel,
                deliveryMemo = request.deliveryMemo,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(SalesTransactionResponse.from(transaction, false)))
    }

    @GetMapping("/{transactionId}/trade-statement")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun tradeStatement(
        authentication: JwtAuthenticationToken,
        @PathVariable transactionId: UUID,
    ): ResponseEntity<ApiResponse<PurchaseStatementDto>> = ResponseEntity.ok(
        ApiResponse.success(
            salesTransactionFacade.getTradeStatement(
                jwtActorResolver.resolve(authentication),
                transactionId,
            ),
        ),
    )

    @PostMapping("/{transactionId}/reversal")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun reverse(
        authentication: JwtAuthenticationToken,
        @PathVariable transactionId: UUID,
        @Valid @RequestBody request: ReverseSalesTransactionRequest,
    ): ResponseEntity<ApiResponse<SalesTransactionResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        val reversal = salesTransactionFacade.reverse(
            ReverseSalesTransactionCommandDto(
                actor = actor,
                transactionId = transactionId,
                reason = request.reason,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(
                ApiResponse.success(
                    SalesTransactionResponse.from(
                        reversal,
                        actor.role == AuthorizationService.ADMIN_ROLE,
                    ),
                ),
            )
    }
}
