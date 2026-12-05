package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductPriceDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ProductPriceResponse(
    val id: UUID,
    val productId: UUID,
    val unitPrice: BigDecimal,
    val priceType: String,
    val effectiveFrom: LocalDate,
    val effectiveTo: LocalDate?,
    val status: String,
    val createdAt: Instant,
    val createdBy: UUID,
    val changeReason: String?,
    val updatedAt: Instant,
) {
    companion object {
        fun from(dto: ProductPriceDto): ProductPriceResponse = ProductPriceResponse(
            id = dto.id,
            productId = dto.productId,
            unitPrice = dto.unitPrice,
            priceType = dto.priceType,
            effectiveFrom = dto.effectiveFrom,
            effectiveTo = dto.effectiveTo,
            status = dto.status,
            createdAt = dto.createdAt,
            createdBy = dto.createdBy,
            changeReason = dto.changeReason,
            updatedAt = dto.updatedAt,
        )
    }
}
