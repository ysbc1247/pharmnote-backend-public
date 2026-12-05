package com.pharmacy.backend.courier.dto

import java.math.BigDecimal
import java.util.UUID

data class CourierStatementLineDto(
    val productVariantId: UUID,
    val shippedQuantity: Int,
    val saleUnitPrice: BigDecimal,
)
