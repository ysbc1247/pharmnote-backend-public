package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class DeleteCatalogCommandDto(
    val actor: ActorDto,
    val productId: UUID,
    val productVariantId: UUID?,
    val previewVersion: String,
    val idempotencyKey: String,
    val changeReason: String,
)
