package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductCategoryDto
import java.time.Instant
import java.util.UUID

data class ProductCategoryResponse(
    val id: UUID,
    val name: String,
    val active: Boolean,
    val versionToken: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(dto: ProductCategoryDto) = ProductCategoryResponse(
            id = dto.id,
            name = dto.name,
            active = dto.active,
            versionToken = dto.versionToken,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
        )
    }
}
