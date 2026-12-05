package com.pharmacy.backend.visit.dto

import java.math.BigDecimal
import java.time.LocalDate
import java.time.Instant
import java.util.UUID

data class VisitSessionDetailDto(
    val id: UUID,
    val productVariantId: UUID,
    val lineType: String,
    val requestedQuantity: Int,
    val vehicleAvailableSnapshot: Int,
    val securedQuantity: Int,
    val saleQuantity: Int,
    val backorderQuantity: Int,
    val recommendedUnitPrice: BigDecimal?,
    val saleUnitPrice: BigDecimal?,
    val priceChangeReason: String?,
    val note: String?,
    val originalSalesTransactionDetailId: UUID? = null,
    val returnReasonCode: String? = null,
    val unlinkedReturnReason: String? = null,
    val recommendedPriceSourceType: String? = null,
    val recommendedPriceSourceId: UUID? = null,
    val recommendedPriceReferenceDate: LocalDate? = null,
    val priceOverriddenByUserId: UUID? = null,
    val priceOverriddenAt: Instant? = null,
    val updatedAt: Instant,
    val sourceOrderRequestId: UUID? = null,
)
