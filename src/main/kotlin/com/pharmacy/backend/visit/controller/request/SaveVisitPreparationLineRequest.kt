package com.pharmacy.backend.visit.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class SaveVisitPreparationLineRequest(
    val productVariantId: UUID,

    @field:Pattern(
        regexp = "sale|return",
        message = "{validation.lineType.invalid}",
    )
    val lineType: String,

    @field:Min(value = 0, message = "{validation.quantity.nonNegative}")
    val requestedQuantity: Int,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val recommendedUnitPrice: BigDecimal?,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val saleUnitPrice: BigDecimal?,

    @field:Size(max = 500, message = "{validation.note.size}")
    val note: String?,
    val originalSalesTransactionDetailId: UUID? = null,
    val returnReasonCode: String? = null,
    val unlinkedReturnReason: String? = null,
    @field:Size(max = 500) val priceChangeReason: String? = null,
    val sourceOrderRequestId: UUID? = null,
)
