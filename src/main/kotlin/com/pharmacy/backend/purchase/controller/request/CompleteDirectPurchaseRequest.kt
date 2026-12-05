package com.pharmacy.backend.purchase.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class DirectPurchaseLineRequest(
    @field:NotNull val supplierProductId: UUID,
    @field:NotNull val productVariantId: UUID,
    @field:NotNull val packUnitId: UUID,
    @field:Positive val quantity: Int,
    @field:DecimalMin(value = "0", inclusive = false)
    val purchaseBaseUnitPrice: BigDecimal? = null,
    @field:Size(max = 20) val lineAction: String = "purchase",
    @field:Size(max = 40) val returnReasonCode: String? = null,
    @field:Size(max = 2000) val returnMemo: String? = null,
)

data class CompleteDirectPurchaseRequest(
    @field:NotNull val supplierId: UUID,
    @field:NotEmpty @field:Size(max = 200) @field:Valid
    val lines: List<DirectPurchaseLineRequest>,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)
