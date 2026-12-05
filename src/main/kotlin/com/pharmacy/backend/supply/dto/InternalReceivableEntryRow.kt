package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InternalReceivableEntryRow(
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
)
