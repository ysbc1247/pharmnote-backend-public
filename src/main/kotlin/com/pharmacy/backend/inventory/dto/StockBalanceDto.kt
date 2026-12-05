package com.pharmacy.backend.inventory.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class StockBalanceDto(
    val id: UUID,
    val stockLocationId: UUID,
    val stockLocationName: String? = null,
    val stockLocationType: String? = null,
    val productVariantId: UUID,
    val productVariantName: String? = null,
    val productVariantSku: String? = null,
    val quantity: Int,
    val averageUnitCost: BigDecimal,
    val lastMovementAt: Instant?,
    val updatedAt: Instant,
    val productId: UUID? = null,
    val productName: String? = null,
    val variantName: String? = null,
    val productSpecification: String? = null,
    val baseUnitCode: String? = null,
    val productCategory: String? = null,
    val productFamilyId: UUID? = null,
    val productFamilyName: String? = null,
    val stockLocationOwnerName: String? = null,
    val stockLocationStatus: String? = null,

)
