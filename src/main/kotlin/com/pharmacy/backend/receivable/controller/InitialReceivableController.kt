package com.pharmacy.backend.receivable.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.receivable.controller.request.CreateInitialReceivableRequest
import com.pharmacy.backend.receivable.controller.response.InitialReceivableRegisteredResponse
import com.pharmacy.backend.receivable.controller.response.InitialReceivableStatusResponse
import com.pharmacy.backend.receivable.dto.InitialReceivableCommandDto
import com.pharmacy.backend.receivable.facade.InitialReceivableFacade
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse as OpenApiResponse
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/accounts/{accountId}/initial-receivable")
class InitialReceivableController(
    private val initialReceivableFacade: InitialReceivableFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @Operation(operationId = "getInitialReceivable")
    @GetMapping
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
    ): ResponseEntity<ApiResponse<InitialReceivableStatusResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            InitialReceivableStatusResponse.from(
                initialReceivableFacade.get(
                    actor = jwtActorResolver.resolve(authentication),
                    accountId = accountId,
                ),
            ),
        ),
    )

    @Operation(operationId = "createInitialReceivable")
    @OpenApiResponse(responseCode = "201", description = "Initial receivable created")
    @PostMapping
    fun create(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @RequestBody request: CreateInitialReceivableRequest,
    ): ResponseEntity<ApiResponse<InitialReceivableRegisteredResponse>> {
        val registered = initialReceivableFacade.create(
            InitialReceivableCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = accountId,
                amount = request.amount,
                effectiveBusinessDate = request.effectiveBusinessDate,
                memo = request.memo,
                idempotencyKey = request.idempotencyKey,
                expectedReceivableVersion = request.expectedReceivableVersion,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse.success(InitialReceivableRegisteredResponse.from(registered)),
        )
    }
}
