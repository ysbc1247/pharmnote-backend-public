package com.pharmacy.backend.courier.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CourierRequestDto(
    val id: UUID,
    val requestNo: String? = null,
    val accountId: UUID,
    val accountName: String? = null,
    val salesRepUserId: UUID,
    val salesRepName: String? = null,
    val supplierId: UUID?,
    val fulfillmentStockLocationId: UUID? = null,
    val supplierName: String? = null,
    val fulfillmentSourceType: String? = null,
    val currentStockShortageVariantCount: Int? = null,
    val currentStockAvailability: List<com.pharmacy.backend.courier.dto.CourierStockAvailabilityDto>? = null,
    val priceProvenanceRefreshRequired: Boolean = false,
    val status: String,
    val recipientNameSnapshot: String,
    val phoneSnapshot: String,
    val addressLine1Snapshot: String,
    val addressLine2Snapshot: String?,
    val postalCodeSnapshot: String?,
    val requestedAt: Instant,
    val completedAt: Instant?,
    val note: String?,
    val details: List<CourierRequestDetailDto>,
    val goodsSettlementAmount: BigDecimal? = null,
    val shippingFee: BigDecimal? = null,
    val representativeSettlementTotal: BigDecimal? = null,
    val representativeBalanceAfter: BigDecimal? = null,
    val shippingFeeConfirmedAt: Instant? = null,
    val shippingFeeConfirmedByUserId: UUID? = null,
    val shippingFeeConfirmedByUserName: String? = null,
    val shippingFeeConfirmed: Boolean = false,
)
