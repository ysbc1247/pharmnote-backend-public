package com.pharmacy.backend.visit.dto

import java.util.UUID
import java.math.BigDecimal
import java.time.Instant

data class VisitHistoryTransactionLineDto(
    val id: UUID,
    val visitDetailId: UUID?,
    val productVariantId: UUID,
    val productName: String,
    val variantName: String,
    val lineType: String,
    val quantity: Int,
    val effectiveQuantity: Int?,
)
