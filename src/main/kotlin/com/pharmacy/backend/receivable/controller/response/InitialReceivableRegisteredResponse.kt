package com.pharmacy.backend.receivable.controller.response

import com.pharmacy.backend.receivable.dto.InitialReceivableRegisteredDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InitialReceivableRegisteredResponse(
    val rcvId: UUID,
    val accountId: UUID,
    val initialReceivableAmount: BigDecimal,
    val currentReceivableAmount: BigDecimal,
    val receivableVersion: Long,
    val effectiveBusinessDate: LocalDate,
    val memo: String,
    val registeredAt: Instant,
    val registeredByUserId: UUID,
    val registeredByName: String?,
) {
    companion object {
        fun from(dto: InitialReceivableRegisteredDto): InitialReceivableRegisteredResponse =
            InitialReceivableRegisteredResponse(
                rcvId = dto.rcvId,
                accountId = dto.accountId,
                initialReceivableAmount = dto.initialReceivableAmount,
                currentReceivableAmount = dto.currentReceivableAmount,
                receivableVersion = dto.receivableVersion,
                effectiveBusinessDate = dto.effectiveBusinessDate,
                memo = dto.memo,
                registeredAt = dto.registeredAt,
                registeredByUserId = dto.registeredByUserId,
                registeredByName = dto.registeredByName,
            )
    }
}
