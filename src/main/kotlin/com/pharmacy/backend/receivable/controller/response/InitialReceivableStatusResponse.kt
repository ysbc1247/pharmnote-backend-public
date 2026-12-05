package com.pharmacy.backend.receivable.controller.response

import com.pharmacy.backend.receivable.dto.InitialReceivableStatusDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InitialReceivableStatusResponse(
    val accountId: UUID,
    val initialReceivableRegistered: Boolean,
    val initialReceivableAmount: BigDecimal?,
    val currentReceivableAmount: BigDecimal,
    val receivableVersion: Long,
    val effectiveBusinessDate: LocalDate?,
    val memo: String?,
    val registeredAt: Instant?,
    val registeredByUserId: UUID?,
    val registeredByName: String?,
    val canCreate: Boolean,
    val cannotCreateReason: String?,
) {
    companion object {
        fun from(dto: InitialReceivableStatusDto): InitialReceivableStatusResponse =
            InitialReceivableStatusResponse(
                accountId = dto.accountId,
                initialReceivableRegistered = dto.initialReceivableRegistered,
                initialReceivableAmount = dto.initialReceivableAmount,
                currentReceivableAmount = dto.currentReceivableAmount,
                receivableVersion = dto.receivableVersion,
                effectiveBusinessDate = dto.effectiveBusinessDate,
                memo = dto.memo,
                registeredAt = dto.registeredAt,
                registeredByUserId = dto.registeredByUserId,
                registeredByName = dto.registeredByName,
                canCreate = dto.canCreate,
                cannotCreateReason = dto.cannotCreateReason,
            )
    }
}
