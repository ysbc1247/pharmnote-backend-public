package com.pharmacy.backend.receivable.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InitialReceivableStatusDto(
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
)
