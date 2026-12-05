package com.pharmacy.backend.inventory.controller.response

import com.pharmacy.backend.inventory.dto.StockBalanceDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class StockBalanceResponse(
    val id: UUID,
    val stockLocationId: UUID,
    val stockLocationName: String?,
    val stockLocationType: String?,
    val productVariantId: UUID,
    val productVariantName: String?,
    val productVariantSku: String?,
    val quantity: Int,
    val averageUnitCost: BigDecimal?,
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

) {
    companion object {
        fun from(dto: StockBalanceDto, includeCost: Boolean = true): StockBalanceResponse = StockBalanceResponse(
            id = dto.id,
            stockLocationId = dto.stockLocationId,
            stockLocationName = dto.stockLocationName,
            stockLocationType = dto.stockLocationType,
            productVariantId = dto.productVariantId,
            productVariantName = dto.productVariantName,
            productVariantSku = dto.productVariantSku,
            quantity = dto.quantity,
            averageUnitCost = dto.averageUnitCost.takeIf { includeCost },
            lastMovementAt = dto.lastMovementAt,
            updatedAt = dto.updatedAt,
            productId = dto.productId,
            productName = dto.productName,
            variantName = dto.variantName,
            productSpecification = dto.productSpecification,
            baseUnitCode = dto.baseUnitCode,
            productCategory = dto.productCategory,
            productFamilyId = dto.productFamilyId,
            productFamilyName = dto.productFamilyName,
            stockLocationOwnerName = dto.stockLocationOwnerName,
            stockLocationStatus = dto.stockLocationStatus,

        )
    }
}
