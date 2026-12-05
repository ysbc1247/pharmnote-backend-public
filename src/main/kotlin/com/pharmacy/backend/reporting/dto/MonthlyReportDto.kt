package com.pharmacy.backend.reporting.dto

import java.math.BigDecimal
import java.time.YearMonth
import java.util.UUID

data class MonthlyReportDto(
    val month: YearMonth,
    val purchaseBySupplier: List<SupplierPurchaseReportRowDto>,
    val purchaseByPurchaser: List<PurchaserPurchaseReportRowDto>,
    val internalSupplyBySalesRep: List<InternalSupplyReportRowDto>,
    val productProfitability: List<ProductProfitabilityReportRowDto>,
)

data class SupplierPurchaseReportRowDto(
    val supplierId: UUID,
    val supplierName: String,
    val purchaseType: String,
    val quantity: Long,
    val amount: BigDecimal,
)

data class PurchaserPurchaseReportRowDto(
    val purchaserUserId: UUID,
    val purchaserName: String,
    val purchaseType: String,
    val quantity: Long,
    val amount: BigDecimal,
)

data class InternalSupplyReportRowDto(
    val salesRepUserId: UUID,
    val salesRepName: String,
    val quantity: Long,
    val amount: BigDecimal,
    val productLines: List<InternalSupplyProductLineReportDto>,
)

data class InternalSupplyProductLineReportDto(
    val productFamilyId: UUID?,
    val productFamilyName: String?,
    val productId: UUID,
    val productName: String,
    val productVariantId: UUID,
    val productVariantName: String,
    val productVariantSku: String,
    val quantity: Long,
    val amount: BigDecimal,
)

data class ProductProfitabilityReportRowDto(
    val productId: UUID,
    val productName: String,
    val purchasedQuantity: Long,
    val purchaseAmount: BigDecimal,
    val internalSupplyQuantity: Long,
    val internalSupplyAmount: BigDecimal,
    val salesQuantity: Long,
    val salesAmount: BigDecimal,
    val companyProfit: BigDecimal,
    val salesRepProfit: BigDecimal,
    val totalProfit: BigDecimal,
)
