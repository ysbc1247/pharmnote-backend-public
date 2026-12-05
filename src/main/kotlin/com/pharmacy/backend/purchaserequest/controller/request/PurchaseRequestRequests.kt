package com.pharmacy.backend.purchaserequest.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class PurchaseRequestLineRequest(
    @field:NotNull val supplierProductId: UUID,
    @field:NotNull val productVariantId: UUID,
    @field:NotNull val chargeablePackUnitId: UUID,
    @field:Positive val chargeableQuantity: Int,
    val bonusPackUnitId: UUID?,
    @field:PositiveOrZero val bonusQuantity: Int = 0,
    @field:Size(max = 2000) val promotionMemo: String?,
    @field:Size(max = 20) val lineAction: String = "purchase",
    @field:DecimalMin(value = "0", inclusive = false)
    val purchaseBaseUnitPrice: BigDecimal? = null,
    @field:Size(max = 40) val returnReasonCode: String? = null,
    @field:Size(max = 2000) val returnMemo: String? = null,
)

data class CreatePurchaseRequestDraftRequest(
    @field:NotNull val supplierId: UUID,
    @field:NotEmpty @field:Size(max = 100) @field:Valid
    val lines: List<PurchaseRequestLineRequest>,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)

data class SavePurchaseRequestDraftRequest(
    @field:PositiveOrZero val versionToken: Long,
    @field:NotEmpty @field:Size(max = 100) @field:Valid
    val lines: List<PurchaseRequestLineRequest>,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)

data class PurchaseRequestActionRequest(
    @field:PositiveOrZero val versionToken: Long,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)

data class ReturnPurchaseRequestRequest(
    @field:PositiveOrZero val versionToken: Long,
    @field:NotBlank @field:Size(max = 30) val reasonCode: String,
    @field:Size(max = 2000) val memo: String?,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
    @field:Valid @field:Size(max = 100)
    @field:io.swagger.v3.oas.annotations.media.Schema(requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED)
    val lineRemarks: List<PurchaseRequestLineRemarkRequest> = emptyList(),
)

data class PurchaseRequestLineRemarkRequest(
    @field:NotNull val requestDetailId: UUID,
    @field:NotBlank @field:Size(max = 500) val remark: String,
)

data class AdjustPurchaseRequestPriceRequest(
    @field:NotNull val requestDetailId: UUID,
    @field:PositiveOrZero val versionToken: Long,
    @field:DecimalMin(value = "0", inclusive = false)
    @field:jakarta.validation.constraints.Digits(integer = 14, fraction = 4)
    val adjustedPurchaseBaseUnitPrice: BigDecimal,
    @field:Size(max = 40) val reasonCode: String? = null,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)

data class PrintPurchaseStatementRequest(
    @field:NotBlank @field:Size(max = 10) val outputFormat: String,
    @field:Size(max = 2000) val printReason: String?,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)
