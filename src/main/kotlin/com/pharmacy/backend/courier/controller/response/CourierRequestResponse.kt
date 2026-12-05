package com.pharmacy.backend.courier.controller.response

import java.math.BigDecimal
import com.pharmacy.backend.courier.dto.CourierRequestDto
import java.time.Instant
import java.util.UUID

data class CourierRequestResponse(
    val id: UUID,
    val requestNo: String?,
    val accountId: UUID,
    val accountName: String?,
    val salesRepUserId: UUID,
    val salesRepName: String?,
    val supplierId: UUID?,
    val supplierName: String?,
    val fulfillmentSourceType: String?,
    val fulfillmentStockLocationId: UUID?,
    val currentStockShortageVariantCount: Int? = null,
    val currentStockAvailability: List<CourierStockAvailabilityResponse>? = null,
    val priceProvenanceRefreshRequired: Boolean = false,
    val status: String,
    val recipientName: String,
    val phone: String,
    val addressLine1: String,
    val addressLine2: String?,
    val postalCode: String?,
    val requestedAt: Instant,
    val completedAt: Instant?,
    val note: String?,
    val lines: List<CourierRequestDetailResponse>,
    val goodsSettlementAmount: BigDecimal? = null,
    val shippingFee: BigDecimal? = null,
    val representativeSettlementTotal: BigDecimal? = null,
    val representativeBalanceAfter: BigDecimal? = null,
    val shippingFeeConfirmedAt: Instant? = null,
    val shippingFeeConfirmedByUserId: UUID? = null,
    val shippingFeeConfirmedByUserName: String? = null,
    val shippingFeeConfirmed: Boolean = false,
) {
    companion object {
        fun from(dto: CourierRequestDto): CourierRequestResponse =
            CourierRequestResponse(
                id = dto.id,
                goodsSettlementAmount = dto.goodsSettlementAmount,
                shippingFee = dto.shippingFee,
                representativeSettlementTotal = dto.representativeSettlementTotal,
                representativeBalanceAfter = dto.representativeBalanceAfter,
                shippingFeeConfirmedAt = dto.shippingFeeConfirmedAt,
                shippingFeeConfirmedByUserId = dto.shippingFeeConfirmedByUserId,
                shippingFeeConfirmedByUserName = dto.shippingFeeConfirmedByUserName,
                shippingFeeConfirmed = dto.shippingFeeConfirmed,
                requestNo = dto.requestNo,
                accountId = dto.accountId,
                accountName = dto.accountName,
                salesRepUserId = dto.salesRepUserId,
                salesRepName = dto.salesRepName,
                supplierId = dto.supplierId,
                supplierName = dto.supplierName,
                fulfillmentSourceType = dto.fulfillmentSourceType,
                fulfillmentStockLocationId = dto.fulfillmentStockLocationId,
                status = dto.status,
                currentStockShortageVariantCount = dto.currentStockShortageVariantCount,
                currentStockAvailability = dto.currentStockAvailability?.map(CourierStockAvailabilityResponse::from),
                priceProvenanceRefreshRequired = dto.priceProvenanceRefreshRequired,
                recipientName = dto.recipientNameSnapshot,
                phone = dto.phoneSnapshot,
                addressLine1 = dto.addressLine1Snapshot,
                addressLine2 = dto.addressLine2Snapshot,
                postalCode = dto.postalCodeSnapshot,
                requestedAt = dto.requestedAt,
                completedAt = dto.completedAt,
                note = dto.note,
                lines = dto.details.map(CourierRequestDetailResponse::from),
            )
    }
}
