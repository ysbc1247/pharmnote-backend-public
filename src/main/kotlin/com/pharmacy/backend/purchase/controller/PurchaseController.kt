package com.pharmacy.backend.purchase.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.purchase.controller.request.CreatePurchaseRequest
import com.pharmacy.backend.purchase.controller.request.ReversePurchaseRequest
import com.pharmacy.backend.purchase.controller.response.PurchaseTransactionResponse
import com.pharmacy.backend.purchase.dto.CreatePurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PostPurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PurchaseLineCommandDto
import com.pharmacy.backend.purchase.dto.ReversePurchaseCommandDto
import com.pharmacy.backend.purchase.facade.PurchaseFacade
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
@RequestMapping("/api/v1/purchases")
@PreAuthorize("hasRole('ADMIN')")
class PurchaseController(
    private val purchaseFacade: PurchaseFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<PurchaseTransactionResponse>>> {
        val result = purchaseFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(PurchaseTransactionResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/{purchaseId}")
    fun detail(
        authentication: JwtAuthenticationToken,
        @PathVariable purchaseId: UUID,
    ): ResponseEntity<ApiResponse<PurchaseTransactionResponse>> = ResponseEntity.ok(
        ApiResponse.success(PurchaseTransactionResponse.from(purchaseFacade.detail(jwtActorResolver.resolve(authentication), purchaseId))),
    )

    @PostMapping
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreatePurchaseRequest,
    ): ResponseEntity<ApiResponse<PurchaseTransactionResponse>> {
        val purchase = purchaseFacade.create(
            CreatePurchaseCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplierId = request.supplierId,
                stockLocationId = request.stockLocationId,
                transactionDate = request.transactionDate,
                purchaserUserId = request.purchaserUserId,
                lines = request.lines.map {
                    PurchaseLineCommandDto(
                        supplierProductMappingId = it.supplierProductMappingId,
                        productVariantId = it.productVariantId,
                        packUnitId = it.packUnitId,
                        packCount = it.packCount,
                        purchasedBaseQuantity = it.purchasedBaseQuantity,
                        bonusPackUnitId = it.bonusPackUnitId,
                        bonusPackCount = it.bonusPackCount,
                    )
                },
                note = request.note,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(PurchaseTransactionResponse.from(purchase)))
    }

    @PostMapping("/{purchaseId}/post")
    fun post(
        authentication: JwtAuthenticationToken,
        @PathVariable purchaseId: UUID,
    ): ResponseEntity<ApiResponse<PurchaseTransactionResponse>> {
        val purchase = purchaseFacade.post(
            PostPurchaseCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                purchaseId = purchaseId,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.success(PurchaseTransactionResponse.from(purchase)),
        )
    }

    @PostMapping("/{purchaseId}/reversal")
    fun reverse(
        authentication: JwtAuthenticationToken,
        @PathVariable purchaseId: UUID,
        @Valid @RequestBody request: ReversePurchaseRequest,
    ): ResponseEntity<ApiResponse<PurchaseTransactionResponse>> {
        val reversal = purchaseFacade.reverse(
            ReversePurchaseCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                purchaseId = purchaseId,
                reason = request.reason,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(PurchaseTransactionResponse.from(reversal)))
    }
}
