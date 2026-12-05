package com.pharmacy.backend.accounttransfer.dto

import java.math.BigDecimal
import java.util.UUID

data class AccountTransferPreviewDto(
    val accountId: UUID,
    val fromOwnerUserId: UUID,
    val toOwnerUserId: UUID,
    val receivableBalance: BigDecimal,
    val scheduledVisitCount: Long,
    val openOrderCount: Long,
    val activeVisit: Boolean,
    val canTransfer: Boolean,
    val blockers: List<String>,
    val versionToken: String,
)
