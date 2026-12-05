package com.pharmacy.backend.sales.repository

import java.math.BigDecimal
import java.util.UUID

interface RecentSaleCostProjection {
    fun getProductVariantId(): UUID

    fun getUnitCost(): BigDecimal
}
