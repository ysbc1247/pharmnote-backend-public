package com.pharmacy.backend.catalog.dto

import java.math.BigDecimal
import java.util.UUID

data class BulkCatalogProductCommandDto(
    val clientKey: String,
    val code: String?,
    val name: String,
    val productNameAbbr: String?,
    val categoryId: UUID,
    val defaultSalePrice: BigDecimal,
    val activate: Boolean,
    val variants: List<BulkCatalogVariantCommandDto>,
    val existingFamilyId: UUID? = null,
    val dispatchUnitPrice: BigDecimal? = null,
    val recommendedRetailUnitPrice: BigDecimal? = null,
)
