package com.pharmacy.backend.supplier.controller.response

import com.pharmacy.backend.supplier.dto.SupplierProductMappingDto
import java.time.Instant
import java.util.UUID

data class SupplierProductMappingResponse(
    val id: UUID,
    val supplierId: UUID,
    val productId: UUID,
    val supplierProductCode: String?,
    val supplierProductName: String?,
    val courierDirectEnabled: Boolean,
    val status: String,
    val prices: List<SupplierProductPriceResponse>,
    val createdAt: Instant,
    val updatedAt: Instant,
    val versionToken: Long,
) {
    companion object {
        fun from(dto: SupplierProductMappingDto): SupplierProductMappingResponse =
            SupplierProductMappingResponse(
                id = dto.id,
                supplierId = dto.supplierId,
                productId = dto.productId,
                supplierProductCode = dto.supplierProductCode,
                supplierProductName = dto.supplierProductName,
                courierDirectEnabled = dto.courierDirectEnabled,
                status = dto.status,
                prices = dto.prices.map(SupplierProductPriceResponse::from),
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt,
                versionToken = dto.versionToken,
            )
    }
}
