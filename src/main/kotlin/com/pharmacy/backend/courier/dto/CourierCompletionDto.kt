package com.pharmacy.backend.courier.dto

import java.time.Instant
import java.math.BigDecimal
import java.util.UUID

data class CourierCompletionDto(
    val courierRequestId: UUID,
    val courierShipmentId: UUID,
    val purchaseTransactionId: UUID?,
    val internalSupplyId: UUID?,
    val salesTransactionId: UUID?,
    val receivableLedgerId: UUID?,
    val receivableBalanceAfter: BigDecimal?,
    val shortageOrderRequestIds: List<UUID>,
    val goodsSettlementAmount: BigDecimal? = null,
    val shippingFee: BigDecimal? = null,
    val representativeSettlementTotal: BigDecimal? = null,
    val representativeBalanceAfter: BigDecimal? = null,
    val shippingFeeConfirmedAt: Instant? = null,
    val shippingFeeConfirmedByUserId: UUID? = null,
    val shippingFeeConfirmedByUserName: String? = null,
    val shippingFeeConfirmed: Boolean = false,
)
