package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto

data class BulkCreateCatalogCommandDto(
    val actor: ActorDto,
    val changeReason: String,
    val families: List<BulkCatalogFamilyCommandDto>,
    val independentProducts: List<BulkCatalogProductCommandDto>,
    val idempotencyKey: String? = null,
)
