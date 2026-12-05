package com.pharmacy.backend.catalog.dto

import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class UpdatePackUnitCommandDto(
    val actor: ActorDto,
    val productId: UUID,
    val productVariantId: UUID,
    val packUnitId: UUID,
    val name: String,
    val conversionQuantity: Int,
    val defaultPurchase: Boolean,
    val status: String,
    val versionToken: Long,
    val changeReason: String,
    val unitCode: String? = null,
    val purchaseEnabled: Boolean? = null,
    val displayOrder: Int? = null,
)
