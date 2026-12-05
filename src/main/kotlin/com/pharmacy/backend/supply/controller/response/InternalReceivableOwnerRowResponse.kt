package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalReceivableOwnerRow
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Schema(name = "InternalReceivableOwnerRow")
data class InternalReceivableOwnerRowResponse(
    val id: UUID,
    val responsibleUserId: UUID,
    val responsibleUserName: String?,
    val userStatus: String?,
    val currentBalance: BigDecimal,
    val openingBalance: BigDecimal,
    val increaseAmount: BigDecimal,
    val cancellationAmount: BigDecimal,
    val closingBalance: BigDecimal,
    val updatedAt: Instant,
) {
    companion object {
        fun from(dto: InternalReceivableOwnerRow) = InternalReceivableOwnerRowResponse(
            id = dto.id,
            responsibleUserId = dto.responsibleUserId,
            responsibleUserName = dto.responsibleUserName,
            userStatus = dto.userStatus,
            currentBalance = dto.currentBalance,
            openingBalance = dto.openingBalance,
            increaseAmount = dto.increaseAmount,
            cancellationAmount = dto.cancellationAmount,
            closingBalance = dto.closingBalance,
            updatedAt = dto.updatedAt,
        )
    }
}
