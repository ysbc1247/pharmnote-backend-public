package com.pharmacy.backend.accounttransfer.controller

import com.pharmacy.backend.accounttransfer.controller.request.CreateAccountTransferRequest
import com.pharmacy.backend.accounttransfer.controller.request.PreviewAccountTransferRequest
import com.pharmacy.backend.accounttransfer.controller.response.AccountTransferResponse
import com.pharmacy.backend.accounttransfer.controller.response.AccountTransferPreviewResponse
import com.pharmacy.backend.accounttransfer.dto.CreateAccountTransferCommandDto
import com.pharmacy.backend.accounttransfer.facade.AccountTransferFacade
import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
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
@RequestMapping("/api/v1/account-transfers")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
class AccountTransferController(
    private val accountTransferFacade: AccountTransferFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @Operation(operationId = "listAccountTransferTargets")
    @GetMapping("/targets")
    fun targets(
        authentication: JwtAuthenticationToken,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<com.pharmacy.backend.accounttransfer.controller.response.AccountTransferTargetResponse>>> {
        val result = accountTransferFacade.listTargets(jwtActorResolver.resolve(authentication), PageQueryDto(page, size, search))
        return ResponseEntity.ok(ApiResponse.page(
            result.items.map(com.pharmacy.backend.accounttransfer.controller.response.AccountTransferTargetResponse::from),
            ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
        ))
    }

    @Operation(operationId = "listAccountTransfers")
    @GetMapping
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<AccountTransferResponse>>> {
        val result = accountTransferFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            accountId = accountId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(AccountTransferResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @Operation(operationId = "transferAccountOwner")
    @PostMapping
    fun create(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateAccountTransferRequest,
    ): ResponseEntity<ApiResponse<AccountTransferResponse>> {
        val transfer = accountTransferFacade.create(
            CreateAccountTransferCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                accountId = request.accountId,
                toOwnerUserId = request.toOwnerUserId,
                reason = request.reason,
                idempotencyKey = request.idempotencyKey,
                versionToken = request.versionToken,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(AccountTransferResponse.from(transfer)))
    }

    @Operation(operationId = "getAccountTransfer")
    @GetMapping("/{transferId}")
    fun get(
        authentication: JwtAuthenticationToken,
        @PathVariable transferId: UUID,
    ): ResponseEntity<ApiResponse<AccountTransferResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            AccountTransferResponse.from(
                accountTransferFacade.get(
                    jwtActorResolver.resolve(authentication),
                    transferId,
                ),
            ),
        ),
    )

    @Operation(operationId = "previewAccountOwnerTransfer")
    @PostMapping("/preview")
    fun preview(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: PreviewAccountTransferRequest,
    ): ResponseEntity<ApiResponse<AccountTransferPreviewResponse>> = ResponseEntity.ok(
        ApiResponse.success(
            AccountTransferPreviewResponse.from(
                accountTransferFacade.preview(
                    jwtActorResolver.resolve(authentication),
                    request.accountId,
                    request.toOwnerUserId,
                ),
            ),
        ),
    )
}
