package com.pharmacy.backend.purchase.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.purchase.controller.request.CompleteDirectPurchaseRequest
import com.pharmacy.backend.purchase.controller.response.DirectPurchaseTransactionResponse
import com.pharmacy.backend.purchase.dto.CompleteDirectPurchaseCommandDto
import com.pharmacy.backend.purchase.dto.DirectPurchaseLineCommandDto
import com.pharmacy.backend.purchase.facade.DirectPurchaseFacade
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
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
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/direct-purchases")
@PreAuthorize("hasRole('SALES_REP')")
class DirectPurchaseController(
    private val facade: DirectPurchaseFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @Operation(operationId = "completeDirectPurchase")
    @PostMapping
    fun complete(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CompleteDirectPurchaseRequest,
    ): ResponseEntity<ApiResponse<DirectPurchaseTransactionResponse>> {
        val transaction = facade.complete(
            CompleteDirectPurchaseCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplierId = request.supplierId,
                lines = request.lines.map { line ->
                    DirectPurchaseLineCommandDto(
                        supplierProductId = line.supplierProductId,
                        productVariantId = line.productVariantId,
                        packUnitId = line.packUnitId,
                        quantity = line.quantity,
                        purchaseBaseUnitPrice = line.purchaseBaseUnitPrice,
                        lineAction = line.lineAction,
                        returnReasonCode = line.returnReasonCode,
                        returnMemo = line.returnMemo,
                    )
                },
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(DirectPurchaseTransactionResponse.from(transaction)))
    }

    @Operation(operationId = "listDirectPurchases")
    @GetMapping
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<DirectPurchaseTransactionResponse>>> {
        val result = facade.list(jwtActorResolver.resolve(authentication), page, size)
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(DirectPurchaseTransactionResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @Operation(operationId = "getDirectPurchase")
    @GetMapping("/{transactionId}")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable transactionId: UUID,
    ): ResponseEntity<ApiResponse<DirectPurchaseTransactionResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            DirectPurchaseTransactionResponse.from(
                facade.get(jwtActorResolver.resolve(authentication), transactionId),
            ),
        ),
    )

    @Operation(operationId = "getDirectPurchaseStatement")
    @GetMapping("/{transactionId}/statement")
    fun statement(
        authentication: JwtAuthenticationToken,
        @PathVariable transactionId: UUID,
    ): ResponseEntity<ApiResponse<PurchaseStatementDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.statement(jwtActorResolver.resolve(authentication), transactionId),
        ),
    )
}
