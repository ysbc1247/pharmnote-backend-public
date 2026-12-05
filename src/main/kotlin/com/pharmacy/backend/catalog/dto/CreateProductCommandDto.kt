package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class CreateProductCommandDto(
    val actor: ActorDto,
    val code: String?,
    val name: String,
    val productNameAbbr: String?,
    val categoryId: UUID,
    val productFamilyId: UUID?,
    val familyDisplayOrder: Int?,
    val defaultSalePrice: BigDecimal,
    val priceChangeReason: String,
    val baseUnitCode: String = "EA",
    val memo: String? = null,
)
