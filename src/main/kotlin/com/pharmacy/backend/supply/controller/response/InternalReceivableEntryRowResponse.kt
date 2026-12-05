package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalReceivableEntryRow
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Schema(name = "InternalReceivableEntryRow")
data class InternalReceivableEntryRowResponse(
    val id: UUID,
    val accountId: UUID,
    val responsibleUserName: String?,
    val occurredAt: Instant,
    val entryType: String,
    val channel: String?,
    val number: String?,
    val supplyId: UUID?,
    val courierRequestId: UUID?,
    val statementId: UUID?,
    val originalLedgerId: UUID?,
    val originalSupplyId: UUID?,
    val originalNumber: String?,
    val goodsSettlementAmount: BigDecimal?,
    val shippingFee: BigDecimal?,
    val amountDelta: BigDecimal,
    val balanceAfter: BigDecimal,
    val actorName: String?,
    val remark: String?,
) {
    companion object {
        fun from(dto: InternalReceivableEntryRow) = InternalReceivableEntryRowResponse(
            id = dto.id,
            accountId = dto.accountId,
            responsibleUserName = dto.responsibleUserName,
            occurredAt = dto.occurredAt,
            entryType = dto.entryType,
            channel = dto.channel,
            number = dto.number,
            supplyId = dto.supplyId,
            courierRequestId = dto.courierRequestId,
            statementId = dto.statementId,
            originalLedgerId = dto.originalLedgerId,
            originalSupplyId = dto.originalSupplyId,
            originalNumber = dto.originalNumber,
            goodsSettlementAmount = dto.goodsSettlementAmount,
            shippingFee = dto.shippingFee,
            amountDelta = dto.amountDelta,
            balanceAfter = dto.balanceAfter,
            actorName = dto.actorName,
            remark = dto.remark,
        )
    }
}
