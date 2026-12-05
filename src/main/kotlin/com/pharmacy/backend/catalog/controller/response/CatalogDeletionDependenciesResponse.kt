package com.pharmacy.backend.catalog.controller.response

import java.util.UUID
import com.pharmacy.backend.catalog.dto.CatalogDeletionDependenciesDto

data class CatalogDeletionDependenciesResponse(
    val variants: Long,
    val packUnits: Long,
    val productPrices: Long,
    val supplierMappings: Long,
    val supplierPrices: Long,
    val accountMappings: Long,
) {
    companion object {
        fun from(dto: CatalogDeletionDependenciesDto) = CatalogDeletionDependenciesResponse(
            variants = dto.variants,
            packUnits = dto.packUnits,
            productPrices = dto.productPrices,
            supplierMappings = dto.supplierMappings,
            supplierPrices = dto.supplierPrices,
            accountMappings = dto.accountMappings,
        )
    }
}
