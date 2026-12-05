package com.pharmacy.backend.accounttransfer.controller.response

import com.pharmacy.backend.accounttransfer.dto.AccountTransferPreviewDto
import java.math.BigDecimal
import java.util.UUID

data class AccountTransferPreviewResponse(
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
) {
    companion object {
        fun from(dto: AccountTransferPreviewDto) = AccountTransferPreviewResponse(
            accountId = dto.accountId,
            fromOwnerUserId = dto.fromOwnerUserId,
            toOwnerUserId = dto.toOwnerUserId,
            receivableBalance = dto.receivableBalance,
            scheduledVisitCount = dto.scheduledVisitCount,
            openOrderCount = dto.openOrderCount,
            activeVisit = dto.activeVisit,
            canTransfer = dto.canTransfer,
            blockers = dto.blockers,
            versionToken = dto.versionToken,
        )
    }
}
