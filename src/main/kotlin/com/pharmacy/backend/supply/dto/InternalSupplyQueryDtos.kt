package com.pharmacy.backend.supply.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class CentralSupplyConfigDto(
    val releaseMode: String,
    val policyVersion: Long,
    val changedAt: Instant?,
    val changeReason: String?,
)

data class InternalSupplyCatalogItemDto(
    val productId: UUID,
    val productVariantId: UUID,
    val productCode: String?,
    val productName: String,
    val productNameAbbr: String?,
    val variantName: String,
    val specification: String?,
    val unitCode: String,
    val centralStockQuantity: Int,
    val suggestedDispatchUnitPrice: BigDecimal?,
    val packUnits: List<InternalSupplyPackUnitDto>,
)

data class InternalSupplyPackUnitDto(
    val id: UUID,
    val name: String,
    val unitCode: String,
    val conversionQuantity: Int,
)

data class InternalReceivableAccountDto(
    val id: UUID,
    val responsibleUserId: UUID,
    val responsibleUserName: String,
    val currentReceivableAmount: BigDecimal,
    val version: Long,
    val updatedAt: Instant,
)

data class InternalReceivableLedgerDto(
    val id: UUID,
    val accountId: UUID,
    val entryType: String,
    val amountDelta: BigDecimal,
    val balanceAfter: BigDecimal,
    val sourceInternalSupplyId: UUID?,
    val occurredAt: Instant,
    val remark: String?,
    val goodsSettlementAmount: BigDecimal? = null,
    val shippingFee: BigDecimal? = null,
)

data class InternalSupplyStatementDto(
    val id: UUID,
    val statementNo: String,
    val status: String,
    val statementDate: LocalDate,
    val sellerName: String,
    val sellerRegistrationNoSnapshot: String?,
    val buyerName: String,
    val buyerRegistrationNoSnapshot: String?,
    val responsibleUserName: String,
    val totalAmount: BigDecimal,
    val supplyAmount: BigDecimal,
    val vatAmount: BigDecimal,
    val previousReceivableBalance: BigDecimal?,
    val currentReceivableBalance: BigDecimal?,
    val reversalOfStatementId: UUID?,
    val lines: List<InternalSupplyStatementLineDto>,
)

data class InternalSupplyStatementLineDto(
    val lineNo: Int,
    val productCode: String?,
    val productName: String,
    val variantName: String?,
    val unitCode: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
    val enteredQuantitySnapshot: Int?,
    val packUnitNameSnapshot: String?,
    val packUnitCodeSnapshot: String?,
    val baseUnitsPerPackSnapshot: Int?,
    val packUnitPriceSnapshot: BigDecimal?,
    val packInputDescriptionSnapshot: String?,
)
