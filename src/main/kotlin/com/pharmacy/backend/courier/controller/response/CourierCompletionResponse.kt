package com.pharmacy.backend.courier.controller.response

import java.time.Instant
import com.pharmacy.backend.courier.dto.CourierCompletionDto
import java.math.BigDecimal
import java.util.UUID

data class CourierCompletionResponse(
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
) {
    companion object {
        fun from(dto: CourierCompletionDto): CourierCompletionResponse =
            CourierCompletionResponse(
                courierRequestId = dto.courierRequestId,
                goodsSettlementAmount = dto.goodsSettlementAmount,
                shippingFee = dto.shippingFee,
                representativeSettlementTotal = dto.representativeSettlementTotal,
                representativeBalanceAfter = dto.representativeBalanceAfter,
                shippingFeeConfirmedAt = dto.shippingFeeConfirmedAt,
                shippingFeeConfirmedByUserId = dto.shippingFeeConfirmedByUserId,
                shippingFeeConfirmedByUserName = dto.shippingFeeConfirmedByUserName,
                shippingFeeConfirmed = dto.shippingFeeConfirmed,
                courierShipmentId = dto.courierShipmentId,
                purchaseTransactionId = dto.purchaseTransactionId,
                internalSupplyId = dto.internalSupplyId,
                salesTransactionId = dto.salesTransactionId,
                receivableLedgerId = dto.receivableLedgerId,
                receivableBalanceAfter = dto.receivableBalanceAfter,
                shortageOrderRequestIds = dto.shortageOrderRequestIds,
            )
    }
}
