package com.pharmacy.backend.courier.controller.request

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

data class AdjustCourierPurchasePriceRequest(
    val courierRequestDetailId: UUID,
    @field:DecimalMin(value = "0", inclusive = false)
    val adjustedPurchaseBaseUnitPrice: BigDecimal,
    @field:NotBlank
    @field:Size(max = 500)
    val reason: String,
    @field:NotBlank
    @field:Size(max = 100)
    val idempotencyKey: String,
)
