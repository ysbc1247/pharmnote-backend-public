package com.pharmacy.backend.supply.dto

import java.util.UUID
import java.math.BigDecimal

data class InternalSupplyLineCommandDto(
    val productVariantId: UUID,
    val quantity: Int,
    val finalDispatchUnitPrice: BigDecimal? = null,
    val priceChangeReasonCode: String? = null,
    val priceChangeReasonDetail: String? = null,
)
