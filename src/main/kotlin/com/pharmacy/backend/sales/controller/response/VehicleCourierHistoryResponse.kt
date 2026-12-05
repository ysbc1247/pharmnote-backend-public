package com.pharmacy.backend.sales.controller.response

import com.pharmacy.backend.sales.dto.VehicleCourierHistoryDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class VehicleCourierHistoryResponse(
    val id: UUID,
    val transactionNo: String,
    val accountId: UUID,
    val accountName: String?,
    val transactionAt: Instant,
    val postedAt: Instant?,
    val totalSalesAmount: BigDecimal,
    val deliveryMemo: String?,
    val lines: List<VehicleCourierHistoryLineResponse>,
) {
    companion object {
        fun from(dto: VehicleCourierHistoryDto): VehicleCourierHistoryResponse = VehicleCourierHistoryResponse(
            id = dto.id,
            transactionNo = dto.transactionNo,
            accountId = dto.accountId,
            accountName = dto.accountName,
            transactionAt = dto.transactionAt,
            postedAt = dto.postedAt,
            totalSalesAmount = dto.totalSalesAmount,
            deliveryMemo = dto.deliveryMemo,
            lines = dto.lines.map(VehicleCourierHistoryLineResponse::from),
        )
    }
}
