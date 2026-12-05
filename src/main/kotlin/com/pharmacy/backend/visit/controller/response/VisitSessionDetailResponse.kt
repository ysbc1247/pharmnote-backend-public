package com.pharmacy.backend.visit.controller.response

import com.pharmacy.backend.visit.dto.VisitSessionDetailDto
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Instant
import java.util.UUID

data class VisitSessionDetailResponse(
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
) {
    companion object {
        fun from(dto: VisitSessionDetailDto): VisitSessionDetailResponse =
            VisitSessionDetailResponse(
                id = dto.id,
                productVariantId = dto.productVariantId,
                lineType = dto.lineType,
                requestedQuantity = dto.requestedQuantity,
                vehicleAvailableSnapshot = dto.vehicleAvailableSnapshot,
                securedQuantity = dto.securedQuantity,
                saleQuantity = dto.saleQuantity,
                backorderQuantity = dto.backorderQuantity,
                recommendedUnitPrice = dto.recommendedUnitPrice,
                saleUnitPrice = dto.saleUnitPrice,
                priceChangeReason = dto.priceChangeReason,
                note = dto.note,
                originalSalesTransactionDetailId = dto.originalSalesTransactionDetailId,
                returnReasonCode = dto.returnReasonCode,
                unlinkedReturnReason = dto.unlinkedReturnReason,
                sourceOrderRequestId = dto.sourceOrderRequestId,
                recommendedPriceSourceType = dto.recommendedPriceSourceType,
                recommendedPriceSourceId = dto.recommendedPriceSourceId,
                recommendedPriceReferenceDate = dto.recommendedPriceReferenceDate,
                priceOverriddenByUserId = dto.priceOverriddenByUserId,
                priceOverriddenAt = dto.priceOverriddenAt,
                updatedAt = dto.updatedAt,
            )
    }
}
