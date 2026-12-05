package com.pharmacy.backend.dashboard.repository

import java.math.BigDecimal

interface DashboardAggregateProjection {
    fun getInventoryQuantity(): Long
    fun getInventoryValue(): BigDecimal
    fun getReceivableBalance(): BigDecimal
    fun getSalesTotal(): BigDecimal
    fun getPurchaseTotal(): BigDecimal
    fun getOpenOrderCount(): Long
    fun getPendingCourierCount(): Long
}
