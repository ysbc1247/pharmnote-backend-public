package com.pharmacy.backend.catalog.dto

import java.time.Instant
import java.util.UUID

data class ProductCategoryDto(
    val id: UUID,
    val name: String,
    val active: Boolean,
    val versionToken: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
)
