package com.pharmacy.backend.accounttransfer.controller.request

import java.util.UUID

data class PreviewAccountTransferRequest(
    val accountId: UUID,
    val toOwnerUserId: UUID,
)
