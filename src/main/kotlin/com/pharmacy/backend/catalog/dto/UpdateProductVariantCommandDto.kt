package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpdateProductVariantCommandDto(
    val actor: ActorDto,
    val productId: UUID,
    val productVariantId: UUID,
    val sku: String? = null,
    val variantCode: String?,
    val variantName: String?,
    val displayName: String,
    val specificationText: String?,
    val barcode: String?,
    val baseUnit: String,
    val salesIncrementQuantity: Int,
    val status: String,
    val versionToken: Long,
    val changeReason: String,
    val sizeOption: String? = null,
    val displayOrder: Int? = null,
)
