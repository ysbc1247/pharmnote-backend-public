package com.pharmacy.backend.supply.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.supply.controller.request.CreateInternalSupplyRequest
import com.pharmacy.backend.supply.controller.request.InternalSupplyLineRequest
import com.pharmacy.backend.supply.controller.request.PostInternalSupplyRequest
import com.pharmacy.backend.supply.controller.request.UpdateInternalSupplyDraftRequest
import com.pharmacy.backend.supply.controller.response.CentralSupplyConfigResponse
import com.pharmacy.backend.supply.controller.response.InternalSupplyCatalogItemResponse
import com.pharmacy.backend.supply.controller.response.InternalSupplyResponse
import com.pharmacy.backend.supply.controller.response.InternalSupplyStatementResponse
import com.pharmacy.backend.supply.dto.CreateInternalSupplyDraftCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyLineCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyStateCommandDto
import com.pharmacy.backend.supply.dto.PostInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.SubmitInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.UpdateInternalSupplyDraftCommandDto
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
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/internal-supplies")
class InternalSupplyController(
    private val facade: InternalSupplyWorkflowFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @GetMapping("/config")
    @Operation(operationId = "getCentralSupplyConfig")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun config(authentication: JwtAuthenticationToken) = ResponseEntity.ok(
        ApiResponse.success(
            CentralSupplyConfigResponse.from(
                facade.getConfig(jwtActorResolver.resolve(authentication)),
            ),
        ),
    )

    @GetMapping("/catalog")
    @Operation(operationId = "listCentralSupplyCatalog")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun catalog(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) @Size(max = 100) search: String?,
    ) = ResponseEntity.ok(
        ApiResponse.success(
            facade.catalog(jwtActorResolver.resolve(authentication), search)
                .map(InternalSupplyCatalogItemResponse::from),
        ),
    )

    @GetMapping
    @Operation(operationId = "listInternalSupplies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<InternalSupplyResponse>>> {
        val actor = jwtActorResolver.resolve(authentication)
        val result = facade.list(actor, PageQueryDto(page, size, null))
        return ResponseEntity.ok(
            ApiResponse.page(
                result.items.map {
                    InternalSupplyResponse.from(it, actor.role == AuthorizationService.ADMIN_ROLE)
                },
                ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    @GetMapping("/{supplyId}")
    @Operation(operationId = "getInternalSupply")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        return ResponseEntity.ok(
            ApiResponse.success(
                InternalSupplyResponse.from(
                    facade.get(actor, supplyId),
                    actor.role == AuthorizationService.ADMIN_ROLE,
                ),
            ),
        )
    }

    @PostMapping
    @Operation(operationId = "createInternalSupplyDraft")
    @PreAuthorize("hasRole('SALES_REP')")
    fun create(
        authentication: JwtAuthenticationToken,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
        @Valid @RequestBody request: CreateInternalSupplyRequest,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val actor = jwtActorResolver.resolve(authentication)
        val supply = facade.createDraft(
            CreateInternalSupplyDraftCommandDto(
                actor = actor,
                supplyDate = request.supplyDate,
                lines = request.lines.map(::lineCommand),
                note = request.note,
                idempotencyKey = idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(InternalSupplyResponse.from(supply, false)))
    }

    @PatchMapping("/{supplyId}")
    @Operation(operationId = "updateInternalSupplyDraft")
    @PreAuthorize("hasRole('SALES_REP')")
    fun update(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("If-Match") ifMatch: String,
        @Valid @RequestBody request: UpdateInternalSupplyDraftRequest,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val supply = facade.updateDraft(
            UpdateInternalSupplyDraftCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplyId = supplyId,
                expectedVersion = version(ifMatch),
                supplyDate = request.supplyDate,
                lines = request.lines.map(::lineCommand),
                note = request.note,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(InternalSupplyResponse.from(supply, false)))
    }

    @PostMapping("/{supplyId}/submit")
    @Operation(operationId = "submitInternalSupply")
    @PreAuthorize("hasRole('SALES_REP')")
    fun submit(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("If-Match") ifMatch: String,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
        @Valid @RequestBody(required = false) request: PostInternalSupplyRequest?,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val negative = request ?: PostInternalSupplyRequest()
        val supply = facade.submit(
            SubmitInternalSupplyCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplyId = supplyId,
                expectedVersion = version(ifMatch),
                idempotencyKey = idempotencyKey,
                negativeStockConfirmed = negative.negativeStockConfirmed,
                negativeStockReasonCode = negative.negativeStockReasonCode,
                negativeStockReasonDetail = negative.negativeStockReasonDetail,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(InternalSupplyResponse.from(supply, false)))
    }

    @PostMapping("/{supplyId}/post")
    @Operation(operationId = "postImmediateInternalSupply")
    @PreAuthorize("hasRole('SALES_REP')")
    fun post(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
        @RequestHeader("If-Match") ifMatch: String,
        @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) idempotencyKey: String,
        @Valid @RequestBody(required = false) request: PostInternalSupplyRequest?,
    ): ResponseEntity<ApiResponse<InternalSupplyResponse>> {
        val negative = request ?: PostInternalSupplyRequest()
        val supply = facade.postImmediate(
            PostInternalSupplyCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                supplyId = supplyId,
                expectedVersion = version(ifMatch),
                idempotencyKey = idempotencyKey,
                negativeStockConfirmed = negative.negativeStockConfirmed,
                negativeStockReasonCode = negative.negativeStockReasonCode,
                negativeStockReasonDetail = negative.negativeStockReasonDetail,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(InternalSupplyResponse.from(supply, false)))
    }

    @GetMapping("/{supplyId}/statement")
    @Operation(operationId = "getInternalSupplyStatement")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun statement(
        authentication: JwtAuthenticationToken,
        @PathVariable supplyId: UUID,
    ) = ResponseEntity.ok(
        ApiResponse.success(
            InternalSupplyStatementResponse.from(
                facade.statement(jwtActorResolver.resolve(authentication), supplyId),
            ),
        ),
    )

    private fun lineCommand(request: InternalSupplyLineRequest) = InternalSupplyLineCommandDto(
        productVariantId = request.productVariantId,
        quantity = request.quantity,
        finalDispatchUnitPrice = request.finalDispatchUnitPrice,
        priceChangeReasonCode = request.priceChangeReasonCode,
        priceChangeReasonDetail = request.priceChangeReasonDetail,
    )

    private fun version(ifMatch: String): Long = ifMatch
        .removePrefix("W/")
        .trim()
        .trim('"')
        .toLong()
}
