package com.pharmacy.backend.catalog.controller.response

import java.util.UUID
import com.pharmacy.backend.catalog.dto.CatalogDeletionPreviewDto

data class CatalogDeletionPreviewResponse(
    val product: CatalogDeletionTargetResponse?,
    val variants: List<CatalogDeletionTargetResponse>,
) {
    companion object {
        fun from(dto: CatalogDeletionPreviewDto) = CatalogDeletionPreviewResponse(
            product = dto.product?.let(CatalogDeletionTargetResponse::from),
            variants = dto.variants.map(CatalogDeletionTargetResponse::from),
        )
    }
}
