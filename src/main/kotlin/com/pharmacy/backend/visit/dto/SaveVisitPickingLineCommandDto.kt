package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class SaveVisitPickingLineCommandDto(
    val actor: ActorDto,
    val sessionId: UUID,
    val productVariantId: UUID,
    val securedQuantity: Int,
)
