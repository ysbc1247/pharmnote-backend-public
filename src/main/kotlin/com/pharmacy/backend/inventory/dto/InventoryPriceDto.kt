package com.pharmacy.backend.inventory.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InventoryPriceSummary(
    val productVariantId: UUID,
    val productId: UUID,
    val productName: String,
    val variantName: String,
    val unitCode: String,
    val purchasePriceStatus: String,
    val supplierName: String?,
    val purchaseBaseUnitPrice: BigDecimal?,
    val dispatchUnitPrice: BigDecimal?,
    val defaultAccountSalePrice: BigDecimal?,
    val recommendedRetailPrice: BigDecimal?,
)

data class InventoryPriceSummaries(val today: LocalDate, val timezone: String, val items: List<InventoryPriceSummary>)

data class InventoryPriceHistoryQuery(
    val period: String = "recent",
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
    val search: String = "",
    val transactionType: String = "all",
    val page: Int = 0,
    val size: Int = 30,
)

/** A single selected Variant line. Prices are contractual base-unit snapshots, never effective inventory costs. */
data class InventoryPriceHistoryRow(
    val id: UUID,
    val transactionId: UUID,
    val transactionNumber: String,
    val businessDate: LocalDate,
    val occurredAt: Instant,
    val transactionType: String,
    val partyName: String,
    val partyCode: String?,
    val actorName: String?,
    val lineAction: String,
    val quantity: Int,
    val bonusQuantity: Int,
    val receivedQuantity: Int,
    val unitCode: String,
    val enteredQuantity: Int?,
    val packUnitCode: String?,
    val baseUnitsPerPack: Int?,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
    val status: String,
    val originalTransactionId: UUID?,
    val originalTransactionNumber: String?,
)

data class InventoryPriceHistoryPage(
    val product: InventoryPriceSummary,
    val kind: String,
    val fromDate: LocalDate?,
    val toDate: LocalDate?,
    val timezone: String,
    val items: List<InventoryPriceHistoryRow>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Long,
)
