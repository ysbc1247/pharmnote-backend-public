package com.pharmacy.backend.visit.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.visit.controller.request.AutosaveVisitLineRequest
import com.pharmacy.backend.visit.controller.request.ConfirmVisitClientRequest
import com.pharmacy.backend.visit.controller.request.FinalizeVisitSessionRequest
import com.pharmacy.backend.visit.controller.request.SaveVisitPickingLineRequest
import com.pharmacy.backend.visit.controller.request.SaveVisitPreparationLineRequest
import com.pharmacy.backend.visit.controller.request.SaveVisitPreparationSnapshotRequest
import com.pharmacy.backend.visit.controller.request.StartVisitSessionRequest
import com.pharmacy.backend.visit.controller.response.FinalizeVisitSessionResponse
import com.pharmacy.backend.visit.controller.response.VisitHistoryItemResponse
import com.pharmacy.backend.visit.controller.response.VisitSessionResponse
import com.pharmacy.backend.visit.controller.response.VisitShareMessageResponse
import com.pharmacy.backend.visit.controller.response.VisitSettlementResponse
import com.pharmacy.backend.visit.dto.AutosaveVisitLineCommandDto
import com.pharmacy.backend.visit.dto.ConfirmVisitClientCommandDto
import com.pharmacy.backend.visit.dto.FinalizeVisitSessionCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPickingLineCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPreparationLineCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPreparationSnapshotCommandDto
import com.pharmacy.backend.visit.dto.StartVisitSessionCommandDto
import com.pharmacy.backend.visit.dto.VisitHistoryQueryDto
import com.pharmacy.backend.visit.dto.VisitPreparationSnapshotLineCommandDto
import com.pharmacy.backend.visit.facade.VisitSessionFacade
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.time.LocalDate
import java.util.UUID
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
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
@RequestMapping("/api/v1")
class VisitSessionController(
    private val visitSessionFacade: VisitSessionFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @PostMapping("/accounts/{accountId}/visit-sessions")
    @PreAuthorize("hasRole('SALES_REP')")
    fun start(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @Valid @RequestBody request: StartVisitSessionRequest,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> {
        val session = visitSessionFacade.start(
            StartVisitSessionCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = accountId,
                visitScheduleId = request.visitScheduleId,
                note = request.note,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(VisitSessionResponse.from(session)))
    }

    @Operation(operationId = "listCompletedVisitHistory")
    @GetMapping("/visit-sessions/history")
    @PreAuthorize("hasRole('SALES_REP')")
    fun history(
        authentication: JwtAuthenticationToken,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) fromDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) toDate: LocalDate,
        @RequestParam(required = false) accountId: UUID?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<VisitHistoryItemResponse>>> {
        val result = visitSessionFacade.history(
            VisitHistoryQueryDto(
                actor = jwtActorResolver.resolve(authentication),
                fromDate = fromDate,
                toDate = toDate,
                accountId = accountId,
                page = page,
                size = size,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(VisitHistoryItemResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @GetMapping("/visit-sessions/{sessionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> {
        val session = visitSessionFacade.get(
            jwtActorResolver.resolve(authentication),
            sessionId,
        )
        return ResponseEntity.ok(ApiResponse.success(VisitSessionResponse.from(session)))
    }

    @GetMapping("/visit-sessions/in-progress")
    @PreAuthorize("hasRole('SALES_REP')")
    fun inProgress(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<List<VisitSessionResponse>>> = ResponseEntity.ok(
        ApiResponse.success(
            visitSessionFacade.inProgress(jwtActorResolver.resolve(authentication))
                .map(VisitSessionResponse::from),
        ),
    )

    @PostMapping("/visit-sessions/{sessionId}/cancellation")
    @Operation(operationId = "cancelVisitSession")
    @PreAuthorize("hasRole('SALES_REP')")
    fun cancel(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitSessionResponse.from(
                visitSessionFacade.abandon(
                    jwtActorResolver.resolve(authentication),
                    sessionId,
                ),
            ),
        ),
    )

    @PostMapping("/visit-sessions/{sessionId}/vehicle-check")
    @PreAuthorize("hasRole('SALES_REP')")
    fun confirmVehicleInventory(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitSessionResponse.from(
                visitSessionFacade.confirmVehicleInventory(
                    jwtActorResolver.resolve(authentication),
                    sessionId,
                ),
            ),
        ),
    )

    @GetMapping("/visit-sessions/{sessionId}/settlement-summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun settlement(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ApiResponse<VisitSettlementResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitSettlementResponse.from(
                visitSessionFacade.settlement(
                    jwtActorResolver.resolve(authentication),
                    sessionId,
                ),
            ),
        ),
    )

    @GetMapping("/visit-sessions/{sessionId}/share-message")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun shareMessage(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ApiResponse<VisitShareMessageResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitShareMessageResponse.from(
                visitSessionFacade.shareMessage(
                    jwtActorResolver.resolve(authentication),
                    sessionId,
                ),
            ),
        ),
    )

    @PostMapping("/visit-sessions/{sessionId}/client-confirmation")
    @PreAuthorize("hasRole('SALES_REP')")
    fun confirmClient(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
        @Valid @RequestBody request: ConfirmVisitClientRequest,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitSessionResponse.from(
                visitSessionFacade.confirmClient(
                    ConfirmVisitClientCommandDto(
                        actor = jwtActorResolver.resolve(authentication),
                        sessionId = sessionId,
                        signatureData = request.signatureData,
                        signatureSha256 = request.signatureSha256,
                    ),
                ),
            ),
        ),
    )

    @GetMapping("/visit-sessions/{sessionId}/client-signature")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun clientSignature(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ByteArray> {
        val data = visitSessionFacade.clientSignature(
            jwtActorResolver.resolve(authentication),
            sessionId,
        )
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_JSON)
            .contentLength(data.size.toLong())
            .body(data)
    }

    @PostMapping("/visit-sessions/{sessionId}/restock-completion")
    @PreAuthorize("hasRole('SALES_REP')")
    fun completeRestock(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            VisitSessionResponse.from(
                visitSessionFacade.completeRestock(
                    jwtActorResolver.resolve(authentication),
                    sessionId,
                ),
            ),
        ),
    )

    @PutMapping("/visit-sessions/{sessionId}/lines")
    @PreAuthorize("hasRole('SALES_REP')")
    fun autosaveLine(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
        @Valid @RequestBody request: AutosaveVisitLineRequest,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> {
        val session = visitSessionFacade.autosaveLine(
            AutosaveVisitLineCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                sessionId = sessionId,
                productVariantId = request.productVariantId,
                lineType = request.lineType,
                requestedQuantity = request.requestedQuantity,
                recommendedUnitPrice = request.recommendedUnitPrice,
                saleUnitPrice = request.saleUnitPrice,
                note = request.note,
                originalSalesTransactionDetailId = request.originalSalesTransactionDetailId,
                returnReasonCode = request.returnReasonCode,
                unlinkedReturnReason = request.unlinkedReturnReason,
                priceChangeReason = request.priceChangeReason,
                sourceOrderRequestId = request.sourceOrderRequestId,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitSessionResponse.from(session)))
    }

    @PutMapping("/visit-sessions/{sessionId}/preparation-lines")
    @PreAuthorize("hasRole('SALES_REP')")
    fun savePreparationLine(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
        @Valid @RequestBody request: SaveVisitPreparationLineRequest,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> {
        val session = visitSessionFacade.savePreparationLine(
            SaveVisitPreparationLineCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                sessionId = sessionId,
                productVariantId = request.productVariantId,
                lineType = request.lineType,
                requestedQuantity = request.requestedQuantity,
                recommendedUnitPrice = request.recommendedUnitPrice,
                saleUnitPrice = request.saleUnitPrice,
                note = request.note,
                    originalSalesTransactionDetailId = request.originalSalesTransactionDetailId,
                    returnReasonCode = request.returnReasonCode,
                    unlinkedReturnReason = request.unlinkedReturnReason,
                priceChangeReason = request.priceChangeReason,
                sourceOrderRequestId = request.sourceOrderRequestId,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitSessionResponse.from(session)))
    }

    @PutMapping("/visit-sessions/{sessionId}/preparation")
    @PreAuthorize("hasRole('SALES_REP')")
    fun savePreparationSnapshot(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
        @Valid @RequestBody request: SaveVisitPreparationSnapshotRequest,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> {
        val session = visitSessionFacade.savePreparationSnapshot(
            SaveVisitPreparationSnapshotCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                sessionId = sessionId,
                expectedVersion = request.expectedVersion,
                lines = request.lines.map { line ->
                    VisitPreparationSnapshotLineCommandDto(
                        productVariantId = line.productVariantId,
                        lineType = line.lineType,
                        requestedQuantity = line.requestedQuantity,
                        saleUnitPrice = line.saleUnitPrice,
                        priceChangeReason = line.priceChangeReason,
                        sourceOrderRequestId = line.sourceOrderRequestId,
                        note = line.note,
                    originalSalesTransactionDetailId = line.originalSalesTransactionDetailId,
                    returnReasonCode = line.returnReasonCode,
                    unlinkedReturnReason = line.unlinkedReturnReason,
                    )
                },
                confirmPreparation = request.confirmPreparation,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitSessionResponse.from(session)))
    }

    @PutMapping("/visit-sessions/{sessionId}/picking-lines")
    @PreAuthorize("hasRole('SALES_REP')")
    fun savePickingLine(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
        @Valid @RequestBody request: SaveVisitPickingLineRequest,
    ): ResponseEntity<ApiResponse<VisitSessionResponse>> {
        val session = visitSessionFacade.savePickingLine(
            SaveVisitPickingLineCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                sessionId = sessionId,
                productVariantId = request.productVariantId,
                securedQuantity = request.securedQuantity,
            ),
        )
        return ResponseEntity.ok(ApiResponse.success(VisitSessionResponse.from(session)))
    }

    @PostMapping("/visit-sessions/{sessionId}/finalize")
    @PreAuthorize("hasRole('SALES_REP')")
    fun finalize(
        authentication: JwtAuthenticationToken,
        @PathVariable sessionId: UUID,
        @Valid @RequestBody request: FinalizeVisitSessionRequest,
    ): ResponseEntity<ApiResponse<FinalizeVisitSessionResponse>> {
        val result = visitSessionFacade.finalize(
            FinalizeVisitSessionCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                sessionId = sessionId,
                discountAmount = request.discountAmount,
                paymentMethod = request.paymentMethod,
                paymentAmount = request.paymentAmount,
                note = request.note,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.success(FinalizeVisitSessionResponse.from(result)),
        )
    }
}
