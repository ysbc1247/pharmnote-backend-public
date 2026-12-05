package com.pharmacy.backend.courier.controller.response

import java.math.BigDecimal
import java.util.UUID

data class CourierStatementLineResponse(
    val productVariantId: UUID,
    val shippedQuantity: Int,
    val saleUnitPrice: BigDecimal,
)
