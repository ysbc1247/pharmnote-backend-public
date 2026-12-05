package com.pharmacy.backend.purchase.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class PostPurchaseCommandDto(
    val actor: ActorDto,
    val purchaseId: UUID,
)
