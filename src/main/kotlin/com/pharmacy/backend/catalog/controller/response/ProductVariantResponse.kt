package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.ProductVariantDto
import java.util.UUID

data class ProductVariantResponse(
    val id: UUID,
    val productId: UUID,
    val sku: String?,
    val variantCode: String?,
    val variantName: String?,
    val displayName: String,
    val specificationText: String?,
    val barcode: String?,
    val baseUnit: String,
    val salesIncrementQuantity: Int,
    val status: String,
    val versionToken: Long,
    val packUnits: List<PackUnitResponse>,
    val sizeOption: String?,
    val displayOrder: Int,
) {
    companion object {
        fun from(dto: ProductVariantDto): ProductVariantResponse = ProductVariantResponse(
            id = dto.id,
            productId = dto.productId,
            sku = dto.sku,
            variantCode = dto.variantCode,
            variantName = dto.variantName,
            displayName = dto.displayName,
            specificationText = dto.specificationText,
            barcode = dto.barcode,
            baseUnit = dto.baseUnit,
            salesIncrementQuantity = dto.salesIncrementQuantity,
            status = dto.status,
            versionToken = dto.versionToken,
            packUnits = dto.packUnits.map(PackUnitResponse::from),
            sizeOption = dto.sizeOption,
            displayOrder = dto.displayOrder,
        )
    }
}
