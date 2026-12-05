package com.pharmacy.backend.supplier.dto

import java.time.Instant
import java.util.UUID

data class SupplierDto(
    val id: UUID,
    val code: String,
    val name: String,
    val businessRegistrationNumber: String?,
    val contactName: String?,
    val phone: String?,
    val email: String?,
    val address: String?,
    val courierDirectEnabled: Boolean,
    val supplierRequestEnabled: Boolean,
    val directPurchaseEnabled: Boolean,
    val warehouseReceiptEnabled: Boolean,
    val notes: String?,
    val supplierUserId: UUID?,
    val status: String,
    val productMappings: List<SupplierProductMappingDto> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val versionToken: Long,
)
