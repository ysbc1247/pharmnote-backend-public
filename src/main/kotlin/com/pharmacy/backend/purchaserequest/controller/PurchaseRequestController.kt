package com.pharmacy.backend.purchaserequest.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.purchaserequest.controller.request.AdjustPurchaseRequestPriceRequest
import com.pharmacy.backend.purchaserequest.controller.request.CreatePurchaseRequestDraftRequest
import com.pharmacy.backend.purchaserequest.controller.request.PrintPurchaseStatementRequest
import com.pharmacy.backend.purchaserequest.controller.request.PurchaseRequestActionRequest
import com.pharmacy.backend.purchaserequest.controller.request.PurchaseRequestLineRequest
import com.pharmacy.backend.purchaserequest.controller.request.ReturnPurchaseRequestRequest
import com.pharmacy.backend.purchaserequest.controller.request.SavePurchaseRequestDraftRequest
import com.pharmacy.backend.purchaserequest.dto.AdjustPurchaseRequestPriceCommandDto
import com.pharmacy.backend.purchaserequest.dto.CreatePurchaseRequestDraftCommandDto
import com.pharmacy.backend.purchaserequest.dto.PrintPurchaseStatementCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestActionCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.dto.ReturnPurchaseRequestCommandDto
import com.pharmacy.backend.purchaserequest.dto.SavePurchaseRequestDraftCommandDto
import com.pharmacy.backend.purchaserequest.facade.PurchaseRequestFacade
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
@RequestMapping("/api/v1/purchase-requests")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
class PurchaseRequestController(
    private val facade: PurchaseRequestFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @GetMapping
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) status: Set<String>?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<PurchaseRequestDto>>> {
        val result = facade.list(
            actor = jwtActorResolver.resolve(authentication),
            statuses = status.orEmpty(),
            page = page,
            size = size,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items,
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/{requestId}/history")
    fun history(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @RequestParam(required = false) from: java.time.LocalDate?,
        @RequestParam(required = false) to: java.time.LocalDate?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "50") size: Int,
    ) = ResponseEntity.ok(ApiResponse.success(
        facade.history(jwtActorResolver.resolve(authentication),requestId,from,to,cursor,size),
    ))

    @GetMapping("/{requestId}")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<PurchaseRequestDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.get(jwtActorResolver.resolve(authentication), requestId),
        ),
    )

    @PostMapping
    fun createDraft(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreatePurchaseRequestDraftRequest,
    ): ResponseEntity<ApiResponse<PurchaseRequestDto>> {
        val actor = jwtActorResolver.resolve(authentication)
        val result = facade.createDraft(
            CreatePurchaseRequestDraftCommandDto(
                actor = actor,
                supplierId = request.supplierId,
                lines = request.lines.map { it.toCommand() },
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(result))
    }

    @PutMapping("/{requestId}")
    fun saveDraft(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: SavePurchaseRequestDraftRequest,
    ): ResponseEntity<ApiResponse<PurchaseRequestDto>> {
        val result = facade.saveDraft(
            SavePurchaseRequestDraftCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                requestId = requestId,
                versionToken = request.versionToken,
                lines = request.lines.map { it.toCommand() },
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(result))
    }

    @PostMapping("/{requestId}/submission")
    fun submit(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: PurchaseRequestActionRequest,
    ) = action(authentication, requestId, request, facade::submit)

    @PostMapping("/{requestId}/withdrawal")
    fun withdraw(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: PurchaseRequestActionRequest,
    ) = action(authentication, requestId, request, facade::withdraw)

    @PostMapping("/{requestId}/draft-reopen")
    fun reopen(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: PurchaseRequestActionRequest,
    ) = action(authentication, requestId, request, facade::reopen)

    @PostMapping("/{requestId}/supplier-review")
    fun startSupplierReview(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: PurchaseRequestActionRequest,
    ) = action(authentication, requestId, request, facade::startSupplierReview)

    @PostMapping("/{requestId}/return")
    fun returnRequest(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: ReturnPurchaseRequestRequest,
    ): ResponseEntity<ApiResponse<PurchaseRequestDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.returnRequest(
                ReturnPurchaseRequestCommandDto(
                    actor = jwtActorResolver.resolve(authentication),
                    requestId = requestId,
                    versionToken = request.versionToken,
                    reasonCode = request.reasonCode,
                    memo = request.memo,
                    idempotencyKey = request.idempotencyKey,
                    lineRemarks = request.lineRemarks.map {
                        com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineRemarkCommandDto(it.requestDetailId,it.remark)
                    },
                ),
            ),
        ),
    )

    @io.swagger.v3.oas.annotations.Operation(
        description = "검토 중인 출고 요청의 거래 단가를 연결된 매입처가 수정합니다. 요청 원본 단가와 매입처 기준 단가는 변경하지 않습니다.",
    )
    @PostMapping("/{requestId}/price-adjustments")
    fun adjustPrice(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: AdjustPurchaseRequestPriceRequest,
    ): ResponseEntity<ApiResponse<PurchaseRequestDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.adjustPrice(
                AdjustPurchaseRequestPriceCommandDto(
                    actor = jwtActorResolver.resolve(authentication),
                    requestId = requestId,
                    requestDetailId = request.requestDetailId,
                    versionToken = request.versionToken,
                    adjustedPurchaseBaseUnitPrice = request.adjustedPurchaseBaseUnitPrice,
                    reasonCode = request.reasonCode,
                    idempotencyKey = request.idempotencyKey,
                ),
            ),
        ),
    )

    @PostMapping("/{requestId}/shipment-completion")
    fun complete(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: PurchaseRequestActionRequest,
    ) = action(authentication, requestId, request, facade::complete)

    @GetMapping("/{requestId}/statement")
    fun previewStatement(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
    ): ResponseEntity<ApiResponse<PurchaseStatementDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.previewStatement(jwtActorResolver.resolve(authentication), requestId),
        ),
    )

    @PostMapping("/{requestId}/statement-prints")
    fun printStatement(
        authentication: JwtAuthenticationToken,
        @PathVariable requestId: UUID,
        @Valid @RequestBody request: PrintPurchaseStatementRequest,
    ): ResponseEntity<ApiResponse<PurchaseStatementDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.printStatement(
                PrintPurchaseStatementCommandDto(
                    actor = jwtActorResolver.resolve(authentication),
                    requestId = requestId,
                    outputFormat = request.outputFormat,
                    printReason = request.printReason,
                    idempotencyKey = request.idempotencyKey,
                ),
            ),
        ),
    )

    private fun action(
        authentication: JwtAuthenticationToken,
        requestId: UUID,
        request: PurchaseRequestActionRequest,
        operation: (PurchaseRequestActionCommandDto) -> PurchaseRequestDto,
    ): ResponseEntity<ApiResponse<PurchaseRequestDto>> {
        val command = PurchaseRequestActionCommandDto(
            actor = jwtActorResolver.resolve(authentication),
            requestId = requestId,
            versionToken = request.versionToken,
            idempotencyKey = request.idempotencyKey,
        )
        return ResponseEntity.ok(ApiResponse.success(operation(command)))
    }

    private fun PurchaseRequestLineRequest.toCommand() = PurchaseRequestLineCommandDto(
        supplierProductId = supplierProductId,
        productVariantId = productVariantId,
        chargeablePackUnitId = chargeablePackUnitId,
        chargeableQuantity = chargeableQuantity,
        bonusPackUnitId = bonusPackUnitId,
        bonusQuantity = bonusQuantity,
        promotionMemo = promotionMemo,
        lineAction = lineAction,
        purchaseBaseUnitPrice = purchaseBaseUnitPrice,
        returnReasonCode = returnReasonCode,
        returnMemo = returnMemo,
    )
}
