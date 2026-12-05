package com.pharmacy.backend.transaction.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Read-only filters. Ownership is always resolved by the server, never trusted from these values. */
data class TransactionLedgerQuery(
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
    val ownerId: UUID? = null,
    val accountId: UUID? = null,
    val supplierId: UUID? = null,
    val locationId: UUID? = null,
    val search: String = "",
    val transactionType: String = "all",
    val channel: String = "all",
    val paymentMethod: String = "all",
    val status: String = "all",
    val number: String = "",
    val page: Int = 0,
    val size: Int = 25,
)

data class TransactionLedgerRow(
    val id: UUID,
    val kind: String,
    val businessDate: LocalDate,
    val occurredAt: Instant,
    val number: String?,
    val accountId: UUID?,
    val accountName: String?,
    val accountCode: String?,
    val ownerId: UUID?,
    val ownerName: String?,
    val currentOwnerName: String?,
    val transactionType: String,
    val channel: String?,
    val paymentMethod: String?,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val adjustmentAmount: BigDecimal,
    val balanceAfter: BigDecimal?,
    val status: String,
    val memo: String?,
    val originalId: UUID?,
    val relatedSaleId: UUID?,
    val supplierId: UUID? = null,
    val supplierName: String? = null,
    val supplierCode: String? = null,
    val locationId: UUID? = null,
    val locationName: String? = null,
    val requestNumber: String? = null,
    val purchaseAmount: BigDecimal = BigDecimal.ZERO,
    val purchaseReturnAmount: BigDecimal = BigDecimal.ZERO,
    val netPurchaseAmount: BigDecimal = BigDecimal.ZERO,
    val canReverse: Boolean = false,
)

data class TransactionLedgerTotals(
    val count: Long,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val adjustmentAmount: BigDecimal,
    val purchaseAmount: BigDecimal = BigDecimal.ZERO,
    val purchaseReturnAmount: BigDecimal = BigDecimal.ZERO,
    val netPurchaseAmount: BigDecimal = BigDecimal.ZERO,
)

data class TransactionLedgerSummary(
    val openingBalance: BigDecimal,
    val saleAmount: BigDecimal,
    val returnAmount: BigDecimal,
    val paymentAmount: BigDecimal,
    val adjustmentAmount: BigDecimal,
    val closingBalance: BigDecimal,
    val currentBalance: BigDecimal,
)

data class TransactionLedgerPage(
    val items: List<TransactionLedgerRow>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Long,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val timezone: String,
    val generatedAt: Instant,
    val totals: TransactionLedgerTotals,
    val summary: TransactionLedgerSummary?,
)

data class TransactionLedgerLine(
    val productName: String,
    val variantName: String,
    val action: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
    val bonusQuantity: Int = 0,
)

data class TransactionLedgerLink(val kind: String, val id: UUID, val number: String?)
data class TransactionLedgerDetail(
    val transaction: TransactionLedgerRow,
    val lines: List<TransactionLedgerLine>,
    val links: List<TransactionLedgerLink>,
)
data class TransactionLedgerOption(val id: UUID, val name: String, val code: String?)
data class TransactionLedgerOptions(
    val timezone: String,
    val today: LocalDate,
    val ownerLocked: Boolean,
    val owners: List<TransactionLedgerOption>,
    val accounts: List<TransactionLedgerOption>,
    val suppliers: List<TransactionLedgerOption>,
    val locations: List<TransactionLedgerOption>,
)
