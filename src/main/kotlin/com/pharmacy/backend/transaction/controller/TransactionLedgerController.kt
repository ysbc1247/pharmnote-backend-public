package com.pharmacy.backend.transaction.controller

import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.transaction.dto.TransactionLedgerQuery
import com.pharmacy.backend.transaction.facade.TransactionLedgerFacade
import java.util.UUID
import org.springdoc.core.annotations.ParameterObject
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/transaction-ledger")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP')")
class TransactionLedgerController(private val facade: TransactionLedgerFacade, private val actors: JwtActorResolver) {
    @GetMapping
    fun list(authentication: JwtAuthenticationToken, @ParameterObject @ModelAttribute query: TransactionLedgerQuery) =
        ApiResponse.success(facade.list(actors.resolve(authentication), query, false))

    @GetMapping("/purchases")
    fun purchases(authentication: JwtAuthenticationToken, @ParameterObject @ModelAttribute query: TransactionLedgerQuery) =
        ApiResponse.success(facade.list(actors.resolve(authentication), query, true))

    @GetMapping("/options")
    fun options(authentication: JwtAuthenticationToken, @ParameterObject @ModelAttribute query: TransactionLedgerQuery,
        @RequestParam(defaultValue = "false") purchase: Boolean) =
        ApiResponse.success(facade.options(actors.resolve(authentication), query, purchase))

    @GetMapping("/{kind}/{id}")
    fun detail(authentication: JwtAuthenticationToken, @PathVariable kind: String, @PathVariable id: UUID) =
        ApiResponse.success(facade.detail(actors.resolve(authentication), kind, id))

    @GetMapping("/export", produces = ["application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"])
    fun export(authentication: JwtAuthenticationToken, @ParameterObject @ModelAttribute query: TransactionLedgerQuery,
        @RequestParam(defaultValue = "false") purchase: Boolean, response: jakarta.servlet.http.HttpServletResponse) {
        // Complete authorization and generation before committing response headers; failure is a normal API error.
        val file = java.nio.file.Files.createTempFile("pharmnote-ledger-", ".xlsx")
        try {
            val filename = java.nio.file.Files.newOutputStream(file).use { facade.export(actors.resolve(authentication), query, purchase, it) }
            response.contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            val disposition = if (purchase) "attachment; filename=\"pharmnote-purchases.xlsx\""
                else "attachment; filename=\"ledger.xlsx\"; filename*=UTF-8''" +
                    java.net.URLEncoder.encode(filename, Charsets.UTF_8).replace("+", "%20")
            response.setHeader("Content-Disposition", disposition)
            response.setHeader("Cache-Control", "no-store")
            response.setContentLengthLong(java.nio.file.Files.size(file))
            java.nio.file.Files.newInputStream(file).use { it.copyTo(response.outputStream) }
        } finally { java.nio.file.Files.deleteIfExists(file) }
    }
}
