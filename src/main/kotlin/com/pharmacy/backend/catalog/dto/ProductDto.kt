package com.pharmacy.backend.catalog.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class ProductDto(
    val id: UUID,
    val code: String?,
    val name: String,
    val productNameAbbr: String?,
    val manufacturerName: String?,
    val categoryId: UUID,
    val categoryName: String?,
    val productFamilyId: UUID?,
    val familyDisplayOrder: Int?,
    val defaultSalePrice: BigDecimal,
    val dispatchUnitPrice: BigDecimal? = null,
    val recommendedRetailPrice: BigDecimal? = null,
    val memo: String? = null,
    val baseUnitCode: String? = null,
    val createdByUserId: UUID? = null,
    val updatedByUserId: UUID? = null,
    val createdByUserName: String? = null,
    val updatedByUserName: String? = null,
    val taxType: String,
    val status: String,
    val versionToken: Long,
    val variants: List<ProductVariantDto> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val activationReady: Boolean = false,
    val hasCurrentDefaultSalePrice: Boolean = false,
)
