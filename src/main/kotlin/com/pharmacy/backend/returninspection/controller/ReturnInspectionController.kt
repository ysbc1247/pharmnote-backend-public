package com.pharmacy.backend.returninspection.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.returninspection.controller.request.DisposeReturnRequest
import com.pharmacy.backend.returninspection.controller.response.ReturnInspectionResponse
import com.pharmacy.backend.returninspection.dto.DisposeReturnCommandDto
import com.pharmacy.backend.returninspection.facade.ReturnInspectionFacade
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.util.UUID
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
@RequestMapping("/api/v1/inventory/returns")
class ReturnInspectionController(
    private val returnInspectionFacade: ReturnInspectionFacade,
    private val jwtActorResolver: JwtActorResolver,
) {

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<ReturnInspectionResponse>>> {
        val result = returnInspectionFacade.list(
            actor = jwtActorResolver.resolve(authentication),
            query = PageQueryDto(page = page, size = size, search = null),
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items.map(ReturnInspectionResponse::from),
                meta = ApiPageMeta(
                    page = result.page,
                    size = result.size,
                    totalElements = result.totalElements,
                    totalPages = result.totalPages,
                ),
            ),
        )
    }

    @PostMapping("/{inspectionId}/disposition")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
    fun dispose(
        authentication: JwtAuthenticationToken,
        @PathVariable inspectionId: UUID,
        @Valid @RequestBody request: DisposeReturnRequest,
    ): ResponseEntity<ApiResponse<ReturnInspectionResponse>> {
        val inspection = returnInspectionFacade.dispose(
            DisposeReturnCommandDto(
                actor = jwtActorResolver.resolve(authentication),
                inspectionId = inspectionId,
                disposition = request.disposition,
                destinationStockLocationId = request.destinationStockLocationId,
                reason = request.reason,
                idempotencyKey = request.idempotencyKey,
            ),
        )
        return ResponseEntity.ok(
            ApiResponse.success(ReturnInspectionResponse.from(inspection)),
        )
    }
}
