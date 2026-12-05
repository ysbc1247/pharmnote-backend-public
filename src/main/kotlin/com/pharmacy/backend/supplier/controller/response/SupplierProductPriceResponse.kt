package com.pharmacy.backend.supplier.controller.response

import com.pharmacy.backend.supplier.dto.SupplierProductPriceDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class SupplierProductPriceResponse(
    val id: UUID,
    val supplierProductMappingId: UUID,
    val purchaseBaseUnitPrice: BigDecimal,
    val effectiveFrom: LocalDate,
    val effectiveTo: LocalDate?,
    val status: String,
    val createdAt: Instant,
    val createdBy: UUID,
    val changeReason: String?,
    val updatedAt: Instant,
) {
    companion object {
        fun from(dto: SupplierProductPriceDto): SupplierProductPriceResponse =
            SupplierProductPriceResponse(
                id = dto.id,
                supplierProductMappingId = dto.supplierProductMappingId,
                purchaseBaseUnitPrice = dto.purchaseBaseUnitPrice,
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
