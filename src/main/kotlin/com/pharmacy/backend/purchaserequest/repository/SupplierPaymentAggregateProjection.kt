package com.pharmacy.backend.purchaserequest.repository

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

interface SupplierPaymentAggregateProjection {
    fun getSupplierPayableAccountId(): UUID
    fun getTotalPaymentAmount(): BigDecimal
    fun getAvailableAdvanceAmount(): BigDecimal
    fun getLatestPaymentAt(): Instant?
}
