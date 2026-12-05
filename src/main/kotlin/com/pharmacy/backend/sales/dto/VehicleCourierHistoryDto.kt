package com.pharmacy.backend.sales.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class VehicleCourierHistoryDto(
    val id: UUID,
    val transactionNo: String,
    val accountId: UUID,
    val accountName: String?,
    val transactionAt: Instant,
    val postedAt: Instant?,
    val totalSalesAmount: BigDecimal,
    val deliveryMemo: String?,
    val lines: List<VehicleCourierHistoryLineDto> = emptyList(),
)
