package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductFamilyDto
import java.time.Instant
import java.util.UUID

data class ProductFamilyChildResponse(
    val productId: UUID,
    val code: String?,
    val name: String,
    val familyDisplayOrder: Int,
    val status: String,
    val variants: List<ProductVariantResponse>,
    val currentDefaultSalePrice: ProductPriceResponse?,
)

data class ProductFamilyResponse(
    val id: UUID,
    val familyCode: String?,
    val name: String,
    val categoryId: UUID?,
    val categoryName: String?,
    val displayOrder: Int,
    val memo: String?,
    val active: Boolean,
    val childProductCount: Int,
    val children: List<ProductFamilyChildResponse>,
    val createdByUserId: UUID,
    val updatedByUserId: UUID,
    val createdAt: Instant,
    val updatedAt: Instant,
    val entityVersion: Long,
) {
    companion object {
        fun from(dto: ProductFamilyDto) = ProductFamilyResponse(
            id = dto.id,
            familyCode = dto.familyCode,
            name = dto.name,
            categoryId = dto.categoryId,
            categoryName = dto.categoryName,
            displayOrder = dto.displayOrder,
            memo = dto.memo,
            active = dto.active,
            childProductCount = dto.children.size,
            children = dto.children.map { child ->
                ProductFamilyChildResponse(
                    productId = child.productId,
                    code = child.code,
                    name = child.name,
                    familyDisplayOrder = child.familyDisplayOrder,
                    status = child.status,
                    variants = child.variants.map(ProductVariantResponse::from),
                    currentDefaultSalePrice = child.currentDefaultSalePrice?.let(ProductPriceResponse::from),
                )
            },
            createdByUserId = dto.createdByUserId,
            updatedByUserId = dto.updatedByUserId,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            entityVersion = dto.entityVersion,
        )
    }
}
