package com.pharmacy.backend.sales.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.sales.dto.ManualSalesDraftRequest
import com.pharmacy.backend.sales.dto.PostManualSalesRequest
import com.pharmacy.backend.sales.facade.ManualSalesTransactionFacade
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*
import java.util.UUID

@Validated
@RestController
@RequestMapping("/api/v1/admin/manual-sales-transactions")
@PreAuthorize("hasRole('ADMIN')")
class ManualSalesTransactionController(private val facade: ManualSalesTransactionFacade, private val actors: JwtActorResolver) {
    @GetMapping
    fun list(authentication: JwtAuthenticationToken, @RequestParam(required = false) status: String?,
        @RequestParam(required = false) accountId: UUID?, @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int) =
        facade.list(actors.resolve(authentication), status, accountId, PageQueryDto(page, size, null)).let {
            ResponseEntity.ok(ApiResponse.page(it.items, ApiPageMeta(it.page, it.size, it.totalElements, it.totalPages)))
        }

    @GetMapping("/{id}")
    fun get(authentication: JwtAuthenticationToken, @PathVariable id: UUID) = ResponseEntity.ok(ApiResponse.success(facade.get(actors.resolve(authentication), id)))

    @PostMapping("/preview")
    fun preview(authentication: JwtAuthenticationToken, @Valid @RequestBody request: ManualSalesDraftRequest) =
        ResponseEntity.ok(ApiResponse.success(facade.preview(actors.resolve(authentication), request)))

    @PostMapping
    fun create(authentication: JwtAuthenticationToken, @Valid @RequestBody request: ManualSalesDraftRequest) =
        ResponseEntity.status(201).body(ApiResponse.success(facade.create(actors.resolve(authentication), request)))

    @PutMapping("/{id}")
    fun update(authentication: JwtAuthenticationToken, @PathVariable id: UUID, @Valid @RequestBody request: ManualSalesDraftRequest) =
        ResponseEntity.ok(ApiResponse.success(facade.update(actors.resolve(authentication), id, request)))

    @PostMapping("/{id}/post")
    fun post(authentication: JwtAuthenticationToken, @PathVariable id: UUID, @Valid @RequestBody request: PostManualSalesRequest) =
        ResponseEntity.ok(ApiResponse.success(facade.post(actors.resolve(authentication), id, request)))
}
