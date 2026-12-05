package com.pharmacy.backend.receivable.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.receivable.controller.response.ReceivableLedgerResponse
import com.pharmacy.backend.receivable.facade.ReceivableFacade
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Validated
@RestController
@RequestMapping("/api/v1/accounts/{accountId}/receivables")
class ReceivableController(
    private val receivableFacade: ReceivableFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<ReceivableLedgerResponse>>> {
        val result = receivableFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            accountId = accountId,
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(ReceivableLedgerResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }
}
