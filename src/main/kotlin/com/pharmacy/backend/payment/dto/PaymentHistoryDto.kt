package com.pharmacy.backend.payment.dto

import java.math.BigDecimal

data class PaymentHistoryDto(
    val items: List<PaymentHistoryItemDto>,
    val totalAmount: BigDecimal,
    val totalElements: Long,
    val nextCursor: String?,
)
