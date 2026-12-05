package com.pharmacy.backend.catalog.repository

import java.math.BigDecimal
import java.time.Instant

interface RecentSalePriceProjection {
    fun getPrice(): BigDecimal

    fun getTransactionAt(): Instant
}
