package com.pharmacy.backend.supply.controller.request

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class InternalSupplyLineRequest(
    val productVariantId: UUID,

    @field:Min(value = 1, message = "{validation.quantity.positive}")
    val quantity: Int,

    @field:DecimalMin(value = "0")
    val finalDispatchUnitPrice: BigDecimal? = null,

    @field:Size(max = 30)
    val priceChangeReasonCode: String? = null,

    @field:Size(max = 500)
    val priceChangeReasonDetail: String? = null,
)
