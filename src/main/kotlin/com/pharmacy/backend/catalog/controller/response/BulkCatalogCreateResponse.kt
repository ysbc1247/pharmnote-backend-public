package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.BulkCreateCatalogResultDto

data class BulkCatalogFamilyResultResponse(
    val clientKey: String,
    val family: ProductFamilyResponse,
)

data class BulkCatalogProductResultResponse(
    val clientKey: String,
    val product: ProductResponse,
)

data class BulkCatalogCreateResponse(
    val families: List<BulkCatalogFamilyResultResponse>,
    val products: List<BulkCatalogProductResultResponse>,
    val createdFamilyCount: Int,
    val createdProductCount: Int,
    val createdVariantCount: Int,
    val createdPackUnitCount: Int,
) {
    companion object {
        fun from(dto: BulkCreateCatalogResultDto) = BulkCatalogCreateResponse(
            families = dto.families.map { (clientKey, family) ->
                BulkCatalogFamilyResultResponse(clientKey, ProductFamilyResponse.from(family))
            },
            products = dto.products.map { (clientKey, product) ->
                BulkCatalogProductResultResponse(clientKey, ProductResponse.from(product))
            },
            createdFamilyCount = dto.families.size,
            createdProductCount = dto.products.size,
            createdVariantCount = dto.createdVariantCount,
            createdPackUnitCount = dto.createdPackUnitCount,
        )
    }
}
