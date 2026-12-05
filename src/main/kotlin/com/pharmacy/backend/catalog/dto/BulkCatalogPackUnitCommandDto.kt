package com.pharmacy.backend.catalog.dto

data class BulkCatalogPackUnitCommandDto(
    val name: String,
    val conversionQuantity: Int,
    val defaultPurchase: Boolean,
    val purchaseEnabled: Boolean = true,
)
