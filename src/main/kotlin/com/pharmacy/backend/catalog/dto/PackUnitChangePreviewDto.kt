package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class PackUnitChangePreviewDto(
    val productId: UUID,
    val productVariantId: UUID,
    val packUnitId: UUID,
    val currentConversionQuantity: Int,
    val proposedConversionQuantity: Int,
    val conversionMultiplier: String,
    val historicalTransactionsRemainUnchanged: Boolean,
    val canChange: Boolean,
)
