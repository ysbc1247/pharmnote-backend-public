package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class ProductResponse(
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
    val variants: List<ProductVariantResponse>,
    val createdAt: Instant,
    val updatedAt: Instant,
    val activationReady: Boolean = false,
    val hasCurrentDefaultSalePrice: Boolean = false,
) {
    companion object {
        fun from(dto: ProductDto): ProductResponse = ProductResponse(
            id = dto.id,
            code = dto.code,
            name = dto.name,
            productNameAbbr = dto.productNameAbbr,
            manufacturerName = dto.manufacturerName,
            categoryId = dto.categoryId,
            categoryName = dto.categoryName,
            productFamilyId = dto.productFamilyId,
            familyDisplayOrder = dto.familyDisplayOrder,
            defaultSalePrice = dto.defaultSalePrice,
            dispatchUnitPrice = dto.dispatchUnitPrice,
            recommendedRetailPrice = dto.recommendedRetailPrice,
            memo = dto.memo,
            baseUnitCode = dto.baseUnitCode,
            createdByUserId = dto.createdByUserId,
            updatedByUserId = dto.updatedByUserId,
            createdByUserName = dto.createdByUserName,
            updatedByUserName = dto.updatedByUserName,
            taxType = dto.taxType,
            status = dto.status,
            versionToken = dto.versionToken,
            variants = dto.variants.map(ProductVariantResponse::from),
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            activationReady = dto.activationReady,
            hasCurrentDefaultSalePrice = dto.hasCurrentDefaultSalePrice,
        )
    }
}
