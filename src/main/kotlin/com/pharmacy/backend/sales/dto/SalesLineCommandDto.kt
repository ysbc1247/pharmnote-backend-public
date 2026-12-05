package com.pharmacy.backend.sales.dto

import java.math.BigDecimal
import java.util.UUID

data class SalesLineCommandDto(
    val productVariantId: UUID,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val priceChangeReason: String? = null,
    val lineAction: String? = null,
    val sourceVisitSessionDetailId: UUID? = null,
    val originalSalesTransactionDetailId: UUID? = null,
    val returnReasonCode: String? = null,
    val unlinkedReturnReason: String? = null,
    val frozenPrice: FrozenSalePriceDto? = null,
)
