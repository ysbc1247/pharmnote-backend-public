package com.pharmacy.backend.courier.dto

import java.math.BigDecimal
import java.util.UUID

data class CourierRequestLineCommandDto(
    val productVariantId: UUID,
    val supplierProductMappingId: UUID?,
    val requestedQuantity: Int,
    val saleUnitPrice: BigDecimal,
    val priceChangeReason: String? = null,
    val sourceOrderRequestId: UUID? = null,
)
