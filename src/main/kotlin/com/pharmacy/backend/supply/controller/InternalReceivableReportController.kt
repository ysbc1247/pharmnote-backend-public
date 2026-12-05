package com.pharmacy.backend.supply.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.supply.controller.request.InternalReceivableQueryRequest
import com.pharmacy.backend.supply.controller.response.InternalReceivableEntryPageResponse
import com.pharmacy.backend.supply.controller.response.InternalReceivableOwnerRowResponse
import com.pharmacy.backend.supply.controller.response.InternalReceivableReportResponse
import com.pharmacy.backend.supply.facade.InternalReceivableReportFacade
import jakarta.servlet.http.HttpServletResponse
import java.nio.file.Files
import java.util.UUID
import org.springdoc.core.annotations.ParameterObject
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/admin/internal-receivables/report")
@PreAuthorize("hasRole('ADMIN')")
class InternalReceivableReportController(
    private val facade: InternalReceivableReportFacade,
    private val actors: JwtActorResolver,
) {
    @GetMapping
    fun report(
        authentication: JwtAuthenticationToken,
        @ParameterObject @ModelAttribute query: InternalReceivableQueryRequest,
    ): ApiResponse<InternalReceivableReportResponse> = ApiResponse.success(
        InternalReceivableReportResponse.from(facade.report(actors.resolve(authentication), query.toDto())),
    )

    @GetMapping("/{accountId}/ledger")
    fun ledger(
        authentication: JwtAuthenticationToken,
        @PathVariable accountId: UUID,
        @ParameterObject @ModelAttribute query: InternalReceivableQueryRequest,
    ): ApiResponse<InternalReceivableEntryPageResponse> = ApiResponse.success(
        InternalReceivableEntryPageResponse.from(facade.ledger(actors.resolve(authentication), accountId, query.toDto())),
    )

    @GetMapping("/owners")
    fun options(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "") search: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "100") size: Int,
    ): ApiResponse<List<InternalReceivableOwnerRowResponse>> =
        facade.options(actors.resolve(authentication), search, page, size).let { result ->
            ApiResponse.page(
                result.items.map(InternalReceivableOwnerRowResponse::from),
                ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            )
        }

    @GetMapping("/export", produces = ["application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"])
    fun export(
        authentication: JwtAuthenticationToken,
        @ParameterObject @ModelAttribute query: InternalReceivableQueryRequest,
        @RequestParam(defaultValue = "owners") scope: String,
        @RequestParam(required = false) accountId: UUID?,
        response: HttpServletResponse,
    ) {
        val file = Files.createTempFile("pharmnote-internal-receivables-", ".xlsx")
        try {
            Files.newOutputStream(file).use { output ->
                facade.export(actors.resolve(authentication), query.toDto(), scope, accountId, output)
            }
            response.contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            response.setHeader("Content-Disposition", "attachment; filename=\"pharmnote-internal-receivables.xlsx\"")
            response.setHeader("Cache-Control", "no-store")
            response.setContentLengthLong(Files.size(file))
            Files.newInputStream(file).use { it.copyTo(response.outputStream) }
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
