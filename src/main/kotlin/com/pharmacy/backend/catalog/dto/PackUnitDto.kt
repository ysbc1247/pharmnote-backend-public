package com.pharmacy.backend.catalog.dto

import java.util.UUID

data class PackUnitDto(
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
)
