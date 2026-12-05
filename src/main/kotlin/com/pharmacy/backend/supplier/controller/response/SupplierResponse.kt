package com.pharmacy.backend.supplier.controller.response

import com.pharmacy.backend.supplier.dto.SupplierDto
import java.time.Instant
import java.util.UUID

data class SupplierResponse(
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
    val productMappings: List<SupplierProductMappingResponse>,
    val createdAt: Instant,
    val updatedAt: Instant,
    val versionToken: Long,
) {
    companion object {
        fun from(dto: SupplierDto): SupplierResponse = SupplierResponse(
            id = dto.id,
            code = dto.code,
            name = dto.name,
            businessRegistrationNumber = dto.businessRegistrationNumber,
            contactName = dto.contactName,
            phone = dto.phone,
            email = dto.email,
            address = dto.address,
            courierDirectEnabled = dto.courierDirectEnabled,
            supplierRequestEnabled = dto.supplierRequestEnabled,
            directPurchaseEnabled = dto.directPurchaseEnabled,
            warehouseReceiptEnabled = dto.warehouseReceiptEnabled,
            notes = dto.notes,
            supplierUserId = dto.supplierUserId,
            status = dto.status,
            productMappings = dto.productMappings.map(SupplierProductMappingResponse::from),
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            versionToken = dto.versionToken,
        )
    }
}
