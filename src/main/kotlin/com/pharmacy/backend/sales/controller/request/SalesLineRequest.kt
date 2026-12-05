package com.pharmacy.backend.sales.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class SalesLineRequest(
    val productVariantId: UUID,

    @field:Min(value = 1, message = "{validation.quantity.positive}")
    val quantity: Int,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    val unitPrice: BigDecimal,

    @field:Size(max = 500)
    val priceChangeReason: String? = null,

    val originalSalesTransactionDetailId: UUID? = null,

    @field:Size(max = 50)
    val returnReasonCode: String? = null,

    @field:Size(max = 500)
    val unlinkedReturnReason: String? = null,
)
