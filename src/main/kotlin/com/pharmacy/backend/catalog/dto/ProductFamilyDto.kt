package com.pharmacy.backend.catalog.dto

import java.time.Instant
import java.util.UUID

data class ProductFamilyChildDto(
    val productId: UUID,
    val code: String?,
    val name: String,
    val familyDisplayOrder: Int,
    val status: String,
    val variants: List<ProductVariantDto>,
    val currentDefaultSalePrice: ProductPriceDto?,
)

data class ProductFamilyDto(
    val id: UUID,
    val familyCode: String?,
    val name: String,
    val categoryId: UUID?,
    val categoryName: String?,
    val displayOrder: Int,
    val memo: String?,
    val active: Boolean,
    val children: List<ProductFamilyChildDto>,
    val createdByUserId: UUID,
    val updatedByUserId: UUID,
    val createdAt: Instant,
    val updatedAt: Instant,
    val entityVersion: Long,
)
