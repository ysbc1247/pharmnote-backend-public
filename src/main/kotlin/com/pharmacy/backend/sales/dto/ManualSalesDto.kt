package com.pharmacy.backend.sales.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ManualSalesDraftRequest(
    val accountId: UUID,
    val ownerUserId: UUID,
    val businessDate: LocalDate,
    @field:NotBlank @field:Size(max = 1000) val manualEntryReason: String,
    @field:Size(max = 1000) val memo: String? = null,
    @field:Valid @field:Size(min = 1, max = 100) val lines: List<ManualSalesLineInput>,
    @field:Size(max = 100) val idempotencyKey: String? = null,
    @field:Min(0) val expectedVersion: Long? = null,
)

data class ManualSalesLineInput(
    val productVariantId: UUID,
    @field:Pattern(regexp = "sale|return|sample") val lineAction: String,
    @field:Min(1) val quantity: Int,
    @field:DecimalMin("0") @field:Digits(integer = 14, fraction = 4) val unitPrice: BigDecimal? = null,
    @field:Size(max = 500) val priceOverrideReason: String? = null,
    val originalSalesTransactionDetailId: UUID? = null,
    @field:Size(max = 50) val returnReasonCode: String? = null,
    @field:Size(max = 500) val unlinkedReturnReason: String? = null,
    @field:Size(max = 1000) val memo: String? = null,
)

data class PostManualSalesRequest(
    @field:Min(0) val expectedVersion: Long,
    @field:NotBlank @field:Size(max = 100) val idempotencyKey: String,
)

data class ManualSalesTransactionDto(
    val id: UUID?, val salesTransactionNo: String?, val status: String, val version: Long,
    val accountId: UUID, val ownerUserId: UUID, val businessDate: LocalDate,
    val manualEntryReason: String, val memo: String?, val transactionType: String,
    val createdByUserId: UUID, val postedByUserId: UUID?, val createdAt: Instant?, val postedAt: Instant?,
    val grossSaleAmount: BigDecimal, val returnAmount: BigDecimal, val netSalesAmount: BigDecimal,
    val inventorySourceStockLocationId: UUID?, val lines: List<ManualSalesLineDto>,
)

data class ManualSalesLineDto(
    val id: UUID, val productVariantId: UUID, val lineAction: String, val quantity: Int,
    val unitPrice: BigDecimal, val priceOverrideReason: String?,
    val originalSalesTransactionDetailId: UUID?, val returnReasonCode: String?, val unlinkedReturnReason: String?, val memo: String?,
    val recommendedSaleUnitPrice: BigDecimal, val priceSourceType: String, val priceSourceId: UUID?, val priceReferenceDate: LocalDate,
    val companyCostUnit: BigDecimal, val internalSupplyCostUnit: BigDecimal,
    val amount: BigDecimal, val companyCostAmount: BigDecimal, val internalSupplyAmount: BigDecimal,
    val companyMarginAmount: BigDecimal, val repMarginAmount: BigDecimal, val totalMarginAmount: BigDecimal,
)
