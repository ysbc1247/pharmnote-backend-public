package com.pharmacy.backend.supplier.dto

import java.time.Instant
import java.util.UUID

data class SupplierProductMappingDto(
    val id: UUID,
    val supplierId: UUID,
    val productId: UUID,
    val supplierProductCode: String?,
    val supplierProductName: String?,
    val courierDirectEnabled: Boolean,
    val status: String,
    val prices: List<SupplierProductPriceDto> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val versionToken: Long,
)
