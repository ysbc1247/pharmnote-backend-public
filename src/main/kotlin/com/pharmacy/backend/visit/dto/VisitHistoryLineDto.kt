package com.pharmacy.backend.visit.dto

import java.math.BigDecimal
import java.util.UUID

data class VisitHistoryLineDto(
    val id: UUID,
    val productVariantId: UUID,
    val productName: String,
    val variantName: String,
    val lineType: String,
    val quantity: Int,
    val backorderQuantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
)
