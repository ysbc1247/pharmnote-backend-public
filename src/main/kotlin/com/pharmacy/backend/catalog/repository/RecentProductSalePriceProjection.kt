package com.pharmacy.backend.catalog.repository

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

interface RecentProductSalePriceProjection {
    fun getProductId(): UUID

    fun getPrice(): BigDecimal

    fun getTransactionAt(): Instant
}
