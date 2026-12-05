package com.pharmacy.backend.catalog.controller.response

import java.util.UUID
import io.swagger.v3.oas.annotations.media.Schema
import com.pharmacy.backend.catalog.dto.CatalogDeletionResultDto

data class CatalogDeletionResultResponse(
    @field:Schema(allowableValues = ["product", "variant"]) val targetType: String,
    val productId: UUID,
    val productVariantId: UUID?,
    val deleted: Boolean,
) {
    companion object {
        fun from(dto: CatalogDeletionResultDto) = CatalogDeletionResultResponse(
            targetType = dto.targetType,
            productId = dto.productId,
            productVariantId = dto.productVariantId,
            deleted = dto.deleted,
        )
    }
}
