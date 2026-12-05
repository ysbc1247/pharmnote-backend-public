package com.pharmacy.backend.accounttransfer.controller.response

import java.util.UUID
import com.pharmacy.backend.accounttransfer.dto.AccountTransferTargetDto

data class AccountTransferTargetResponse(val id: UUID, val displayName: String) {
    companion object {
        fun from(dto: AccountTransferTargetDto) = AccountTransferTargetResponse(dto.id, dto.displayName)
    }
}
