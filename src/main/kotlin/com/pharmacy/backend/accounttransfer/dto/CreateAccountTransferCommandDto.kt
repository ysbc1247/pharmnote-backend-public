package com.pharmacy.backend.accounttransfer.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CreateAccountTransferCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val toOwnerUserId: UUID,
    val reason: String?,
    val idempotencyKey: String,
    val versionToken: String? = null,
)
