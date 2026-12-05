package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.PackUnitDto
import java.util.UUID

data class PackUnitResponse(
    val id: UUID,
    val productVariantId: UUID,
    val name: String,
    val conversionQuantity: Int,
    val defaultPurchase: Boolean,
    val status: String,
    val versionToken: Long,
    val unitCode: String,
    val purchaseEnabled: Boolean,
    val displayOrder: Int,
) {
    companion object {
        fun from(dto: PackUnitDto): PackUnitResponse = PackUnitResponse(
            id = dto.id,
            productVariantId = dto.productVariantId,
            name = dto.name,
            conversionQuantity = dto.conversionQuantity,
            defaultPurchase = dto.defaultPurchase,
            status = dto.status,
            versionToken = dto.versionToken,
            unitCode = dto.unitCode,
            purchaseEnabled = dto.purchaseEnabled,
            displayOrder = dto.displayOrder,
        )
    }
}
