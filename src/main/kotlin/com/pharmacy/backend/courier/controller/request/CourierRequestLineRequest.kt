package com.pharmacy.backend.courier.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class CourierRequestLineRequest(
    val productVariantId: UUID,
    val supplierProductMappingId: UUID?,
    @field:Min(1)
    val requestedQuantity: Int,
    @field:DecimalMin("0")
    @field:Digits(integer = 14, fraction = 4)
    val saleUnitPrice: BigDecimal,
    @field:Size(max = 500)
    val priceChangeReason: String? = null,
    val sourceOrderRequestId: UUID? = null,
)
