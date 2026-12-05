package com.pharmacy.backend.catalog.controller.response

import com.pharmacy.backend.catalog.dto.PackUnitChangePreviewDto
import java.util.UUID

data class PackUnitChangePreviewResponse(
    val productId: UUID,
    val productVariantId: UUID,
    val packUnitId: UUID,
    val currentConversionQuantity: Int,
    val proposedConversionQuantity: Int,
    val conversionMultiplier: String,
    val historicalTransactionsRemainUnchanged: Boolean,
    val canChange: Boolean,
) {
    companion object {
        fun from(dto: PackUnitChangePreviewDto) = PackUnitChangePreviewResponse(
            productId = dto.productId,
            productVariantId = dto.productVariantId,
            packUnitId = dto.packUnitId,
            currentConversionQuantity = dto.currentConversionQuantity,
            proposedConversionQuantity = dto.proposedConversionQuantity,
            conversionMultiplier = dto.conversionMultiplier,
            historicalTransactionsRemainUnchanged = dto.historicalTransactionsRemainUnchanged,
            canChange = dto.canChange,
        )
    }
}
