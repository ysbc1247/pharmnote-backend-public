package com.pharmacy.backend.supplier.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class SupplierProductPriceDto(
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
)
