package com.pharmacy.backend.payment.controller.response

import java.math.BigDecimal

data class PaymentHistoryResponse(
    val items: List<PaymentHistoryItemResponse>,
    val totalAmount: BigDecimal,
    val totalElements: Long,
    val nextCursor: String?,
) {
    companion object {
        fun from(dto: com.pharmacy.backend.payment.dto.PaymentHistoryDto) = PaymentHistoryResponse(
            dto.items.map(PaymentHistoryItemResponse::from), dto.totalAmount, dto.totalElements, dto.nextCursor,
        )
    }
}
