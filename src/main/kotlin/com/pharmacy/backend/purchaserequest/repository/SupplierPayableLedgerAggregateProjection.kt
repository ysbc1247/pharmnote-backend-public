package com.pharmacy.backend.purchaserequest.repository

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

interface SupplierPayableLedgerAggregateProjection {
    fun getSupplierPayableAccountId(): UUID
    fun getOpeningBalanceAmount(): BigDecimal
    fun getTotalGrossPurchaseAmount(): BigDecimal
    fun getTotalReturnAmount(): BigDecimal
    fun getLatestTransactionAt(): Instant?
}
