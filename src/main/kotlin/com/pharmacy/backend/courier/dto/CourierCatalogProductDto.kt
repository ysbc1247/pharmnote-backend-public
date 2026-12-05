package com.pharmacy.backend.courier.dto

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class CourierCatalogProductDto(
    val supplierId: UUID,
    val supplierProductMappingId: UUID,
    val productId: UUID,
    val currentPurchaseBaseUnitPrice: BigDecimal?,
    val priceEffectiveFrom: LocalDate?,
    val businessDate: LocalDate,
)
