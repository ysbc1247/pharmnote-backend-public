package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class ConfirmVisitClientCommandDto(
    val actor: ActorDto,
    val sessionId: UUID,
    val signatureData: String,
    val signatureSha256: String,
)
