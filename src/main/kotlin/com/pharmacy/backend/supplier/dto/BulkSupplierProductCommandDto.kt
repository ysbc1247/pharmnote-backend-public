package com.pharmacy.backend.supplier.dto

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class BulkSupplierProductCommandDto(
    val productId: UUID,
    val supplierProductCode: String?,
    val supplierProductName: String?,
    val courierDirectEnabled: Boolean,
    val purchaseBaseUnitPrice: BigDecimal?,
    val priceEffectiveFrom: LocalDate?,
)
