package com.pharmacy.backend.catalog.controller.response

import java.util.UUID
import io.swagger.v3.oas.annotations.media.Schema
import com.pharmacy.backend.catalog.dto.CatalogDeletionTargetDto

data class CatalogDeletionTargetResponse(
    @field:Schema(allowableValues = ["product", "variant"]) val targetType: String,
    val productId: UUID,
    val productVariantId: UUID?,
    val name: String,
    val code: String?,
    val allowed: Boolean,
    val blockers: List<CatalogDeletionBlockerResponse>,
    val dependencies: CatalogDeletionDependenciesResponse,
    val previewVersion: String,
) {
    companion object {
        fun from(dto: CatalogDeletionTargetDto) = CatalogDeletionTargetResponse(
            targetType = dto.targetType,
            productId = dto.productId,
            productVariantId = dto.productVariantId,
            name = dto.name,
            code = dto.code,
            allowed = dto.allowed,
            blockers = dto.blockers.map(CatalogDeletionBlockerResponse::from),
            dependencies = CatalogDeletionDependenciesResponse.from(dto.dependencies),
            previewVersion = dto.previewVersion,
        )
    }
}
