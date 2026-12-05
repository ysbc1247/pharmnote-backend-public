package com.pharmacy.backend.purchaserequest.controller

import com.pharmacy.backend.common.api.ApiPageMeta
import com.pharmacy.backend.common.api.ApiResponse
import com.pharmacy.backend.common.security.JwtActorResolver
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableAccountDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableLedgerDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentDto
import com.pharmacy.backend.purchaserequest.dto.ApplySupplierPaymentCommandDto
import com.pharmacy.backend.purchaserequest.dto.CreateSupplierOpeningBalanceCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableResponsibleUserDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentApplicationResultDto
import com.pharmacy.backend.purchaserequest.dto.ReverseSupplierPaymentCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentReversalResultDto
import com.pharmacy.backend.purchaserequest.facade.PurchaseRequestFacade
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDate
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody

@Validated
@RestController
@RequestMapping("/api/v1/supplier-payables")
@PreAuthorize("hasAnyRole('ADMIN', 'SALES_REP', 'SUPPLIER')")
class SupplierPayableController(
    private val facade: PurchaseRequestFacade,
    private val jwtActorResolver: JwtActorResolver,
) {
    @PostMapping("/{payableAccountId}/payments/{supplierPaymentId}/reversal")
    @PreAuthorize("hasRole('ADMIN')")
    fun reversePayment(
        authentication: JwtAuthenticationToken,
        @PathVariable payableAccountId: UUID,
        @PathVariable supplierPaymentId: UUID,
        @Valid @RequestBody request: ReverseSupplierPaymentRequest,
    ): ResponseEntity<ApiResponse<SupplierPaymentReversalResultDto>> = ResponseEntity.ok(
        ApiResponse.success(facade.reverseSupplierPayment(ReverseSupplierPaymentCommandDto(
            jwtActorResolver.resolve(authentication), payableAccountId, supplierPaymentId,
            request.expectedPayableVersion, request.reason, request.idempotencyKey,
        ))),
    )

    @GetMapping("/responsible-users")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun responsibleUsers(
        authentication: JwtAuthenticationToken,
    ): ResponseEntity<ApiResponse<List<SupplierPayableResponsibleUserDto>>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.listPayableResponsibleUsers(jwtActorResolver.resolve(authentication)),
        ),
    )

    @PostMapping("/opening-balances")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun createOpeningBalance(
        authentication: JwtAuthenticationToken,
        @Valid @RequestBody request: CreateSupplierOpeningBalanceRequest,
    ): ResponseEntity<ApiResponse<SupplierPayableAccountDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.createOpeningBalance(
                CreateSupplierOpeningBalanceCommandDto(
                    actor = jwtActorResolver.resolve(authentication),
                    responsibleUserId = request.responsibleUserId,
                    effectiveBusinessDate = request.effectiveBusinessDate,
                    amount = request.amount,
                    remark = request.remark,
                    idempotencyKey = request.idempotencyKey,
                ),
            ),
        ),
    )

    @PostMapping("/{payableAccountId}/applications")
    @PreAuthorize("hasRole('SUPPLIER')")
    fun applyPayment(
        authentication: JwtAuthenticationToken,
        @PathVariable payableAccountId: UUID,
        @Valid @RequestBody request: ApplySupplierPaymentRequest,
    ): ResponseEntity<ApiResponse<SupplierPaymentApplicationResultDto>> = ResponseEntity.ok(
        ApiResponse.success(
            facade.applySupplierPayment(
                ApplySupplierPaymentCommandDto(
                    actor = jwtActorResolver.resolve(authentication),
                    payableAccountId = payableAccountId,
                    expectedPayableVersion = request.expectedPayableVersion,
                    advancePaymentIdsInSelectionOrder = request.advancePaymentIdsInSelectionOrder,
                    targetLedgerIdsInSelectionOrder = request.targetLedgerIdsInSelectionOrder,
                    cashAmount = request.cashAmount,
                    paymentMethodCode = request.paymentMethodCode,
                    referenceText = request.referenceText,
                    memo = request.memo,
                    idempotencyKey = request.idempotencyKey,
                    paymentDate = request.paymentDate,
                ),
            ),
        ),
    )

    @GetMapping
    fun list(
        authentication: JwtAuthenticationToken,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        from: LocalDate?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        to: LocalDate?,
    ): ResponseEntity<ApiResponse<List<SupplierPayableAccountDto>>> {
        val result = facade.listPayables(
            jwtActorResolver.resolve(authentication),
            page,
            size,
            from,
            to,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items,
                meta = ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    @GetMapping("/{payableAccountId}/ledger")
    fun ledger(
        authentication: JwtAuthenticationToken,
        @PathVariable payableAccountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<SupplierPayableLedgerDto>>> {
        val result = facade.listPayableLedger(
            jwtActorResolver.resolve(authentication),
            payableAccountId,
            page,
            size,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items,
                meta = ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }

    @GetMapping("/{payableAccountId}/payments")
    fun payments(
        authentication: JwtAuthenticationToken,
        @PathVariable payableAccountId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): ResponseEntity<ApiResponse<List<SupplierPaymentDto>>> {
        val result = facade.listSupplierPayments(
            jwtActorResolver.resolve(authentication),
            payableAccountId,
            page,
            size,
        )
        return ResponseEntity.ok(
            ApiResponse.page(
                data = result.items,
                meta = ApiPageMeta(result.page, result.size, result.totalElements, result.totalPages),
            ),
        )
    }
}

data class ReverseSupplierPaymentRequest(
    @param:com.fasterxml.jackson.annotation.JsonProperty(required = true)
    @param:com.fasterxml.jackson.annotation.JsonSetter(nulls = com.fasterxml.jackson.annotation.Nulls.FAIL)
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    @field:Min(0)
    val expectedPayableVersion: Long,
    @field:NotBlank
    @field:Size(max = 500)
    val reason: String,
    @field:NotBlank
    @field:Size(max = 200)
    val idempotencyKey: String,
)

data class CreateSupplierOpeningBalanceRequest(
    val responsibleUserId: UUID,
    val effectiveBusinessDate: LocalDate,
    @field:DecimalMin("0.01")
    val amount: BigDecimal,
    @field:NotBlank
    @field:Size(max = 500)
    val remark: String,
    @field:NotBlank
    @field:Size(max = 200)
    val idempotencyKey: String,
)

data class ApplySupplierPaymentRequest(
    @field:Min(0)
    val expectedPayableVersion: Long,
    @field:Size(max = 100)
    val advancePaymentIdsInSelectionOrder: List<UUID> = emptyList(),
    @field:Size(max = 100)
    val targetLedgerIdsInSelectionOrder: List<UUID> = emptyList(),
    @field:DecimalMin("0")
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999")
    val cashAmount: BigDecimal,
    @field:NotBlank
    val paymentMethodCode: String,
    @field:Size(max = 200)
    val referenceText: String?,
    @field:Size(max = 500)
    val memo: String?,
    @field:NotBlank
    @field:Size(max = 200)
    val idempotencyKey: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "수금일. 생략하면 Tenant의 오늘 날짜이며 미래 날짜는 허용하지 않습니다.")
    val paymentDate: LocalDate? = null,
)
