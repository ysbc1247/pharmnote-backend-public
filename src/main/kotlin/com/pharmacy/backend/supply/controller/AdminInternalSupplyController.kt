package com.pharmacy.backend.supply.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.supply.controller.request.PostInternalSupplyRequest
import com.pharmacy.backend.supply.controller.request.ReturnInternalSupplyRequest
import com.pharmacy.backend.supply.controller.request.UpdateCentralSupplyConfigRequest
import com.pharmacy.backend.supply.controller.response.CentralSupplyConfigResponse
import com.pharmacy.backend.supply.controller.response.InternalReceivableAccountResponse
import com.pharmacy.backend.supply.controller.response.InternalReceivableLedgerResponse
import com.pharmacy.backend.supply.controller.response.InternalSupplyResponse
import com.pharmacy.backend.supply.dto.InternalSupplyStateCommandDto
import com.pharmacy.backend.supply.dto.PostInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReturnInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReverseInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.UpdateCentralSupplyConfigCommandDto
import com.pharmacy.backend.supply.facade.InternalSupplyWorkflowFacade
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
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
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
class AdminInternalSupplyController(
    private val facade: InternalSupplyWorkflowFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @PutMapping("/internal-supplies/config")
    @Operation(operationId = "updateCentralSupplyConfig")
    fun updateConfig(
        authentication: JwtAuthenticationToken,
        @RequestHeader("If-Match") ifMatch: String,
        @Valid @RequestBody request: UpdateCentralSupplyConfigRequest,
    ) = ResponseEntity.ok(
        ApiResponse.success(
            CentralSupplyConfigResponse.from(
                facade.updateConfig(
                    UpdateCentralSupplyConfigCommandDto(
                        actor = jwtActorResolver.resolve(authentication),
                        releaseMode = request.releaseMode,
                        expectedVersion = version(ifMatch),
                        reason = request.reason,
                    ),
                ),
            ),
        ),
    )

    @PostMapping("/internal-supplies/{supplyId}/review")
    @Operation(operationId = "beginInternalSupplyReview")
    fun review(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("If-Match") ifMatch: String,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
    ) = stateResponse(
        facade.beginReview(
            InternalSupplyStateCommandDto(
                jwtActorResolver.resolve(authentication),
                supplyId,
                version(ifMatch),
                idempotencyKey,
            ),
        ),
    )

    @PostMapping("/internal-supplies/{supplyId}/return")
    @Operation(operationId = "returnInternalSupply")
    fun returnForCorrection(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("If-Match") ifMatch: String,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
        @Valid @RequestBody request: ReturnInternalSupplyRequest,
    ) = stateResponse(
        facade.returnForCorrection(
            ReturnInternalSupplyCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplyId = supplyId,
                expectedVersion = version(ifMatch),
                idempotencyKey = idempotencyKey,
                reason = request.reason,
            ),
        ),
    )

    @PostMapping("/internal-supplies/{supplyId}/approve")
    @Operation(operationId = "approveInternalSupply")
    fun approve(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("If-Match") ifMatch: String,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
        @Valid @RequestBody(required = false) request: PostInternalSupplyRequest?,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val negative = request ?: PostInternalSupplyRequest()
        return stateResponse(
            facade.approve(
                PostInternalSupplyCommandDto(
                    actor = jwtActorResolver.resolve(authentication),
                    supplyId = supplyId,
                    expectedVersion = version(ifMatch),
                    idempotencyKey = idempotencyKey,
                    negativeStockConfirmed = negative.negativeStockConfirmed,
                    negativeStockReasonCode = negative.negativeStockReasonCode,
                    negativeStockReasonDetail = negative.negativeStockReasonDetail,
                ),
            ),
        )
    }

    @PostMapping("/internal-supplies/{supplyId}/reversal")
    @Operation(operationId = "reverseInternalSupply")
    fun reverse(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
        @Valid @RequestBody request: ReturnInternalSupplyRequest,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val reversal = facade.reverse(
            ReverseInternalSupplyCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplyId = supplyId,
                reason = request.reason,
                idempotencyKey = idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(InternalSupplyResponse.from(reversal, true)))
    }

    @GetMapping("/internal-receivables")
    @Operation(operationId = "listInternalReceivables")
    fun receivables(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<InternalReceivableAccountResponse>>> {
        val result = facade.listInternalReceivables(jwtActorResolver.resolve(authentication), page, size)
        return ResponseEntity.ok(
            ApiResponse.page(
                result.items.map(InternalReceivableAccountResponse::from),
                ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    @GetMapping("/internal-receivables/{accountId}/ledger")
    @Operation(operationId = "getInternalReceivableLedger")
    fun ledger(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<InternalReceivableLedgerResponse>>> {
        val result = facade.internalReceivableLedger(
            jwtActorResolver.resolve(authentication),
            accountId,
            page,
            size,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                result.items.map(InternalReceivableLedgerResponse::from),
                ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    private fun stateResponse(supply: com.pharmacy.backend.supply.dto.InternalSupplyDto) =
        ResponseEntity.ok(ApiResponse.success(InternalSupplyResponse.from(supply, true)))

    private fun version(ifMatch: String): Long = ifMatch
        .removePrefix("W/")
        .trim()
        .trim('"')
        .toLong()
}
