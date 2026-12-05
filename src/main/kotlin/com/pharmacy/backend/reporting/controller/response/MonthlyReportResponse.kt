package com.pharmacy.backend.reporting.controller.response

import com.pharmacy.backend.reporting.dto.MonthlyReportDto
import java.math.BigDecimal
import java.time.YearMonth
import java.util.UUID

data class MonthlyReportResponse(
    val month: YearMonth,
    val purchaseBySupplier: List<SupplierPurchaseReportRowResponse>,
    val purchaseByPurchaser: List<PurchaserPurchaseReportRowResponse>,
    val internalSupplyBySalesRep: List<InternalSupplyReportRowResponse>,
    val productProfitability: List<ProductProfitabilityReportRowResponse>,
) {
    companion object {
        fun from(dto: MonthlyReportDto, includeCompanyCost: Boolean) = MonthlyReportResponse(
            month = dto.month,
            purchaseBySupplier = dto.purchaseBySupplier.map {
                SupplierPurchaseReportRowResponse(
                    supplierId = it.supplierId,
                    supplierName = it.supplierName,
                    purchaseType = it.purchaseType,
                    quantity = it.quantity,
                    amount = it.amount.takeIf { includeCompanyCost },
                )
            },
            purchaseByPurchaser = dto.purchaseByPurchaser.map {
                PurchaserPurchaseReportRowResponse(
                    purchaserUserId = it.purchaserUserId,
                    purchaserName = it.purchaserName,
                    purchaseType = it.purchaseType,
                    quantity = it.quantity,
                    amount = it.amount.takeIf { includeCompanyCost },
                )
            },
            internalSupplyBySalesRep = dto.internalSupplyBySalesRep.map {
                InternalSupplyReportRowResponse(
                    salesRepUserId = it.salesRepUserId,
                    salesRepName = it.salesRepName,
                    quantity = it.quantity,
                    amount = it.amount,
                    productLines = it.productLines.map { line ->
                        InternalSupplyProductLineReportResponse(
                            productFamilyId = line.productFamilyId,
                            productFamilyName = line.productFamilyName,
                            productId = line.productId,
                            productName = line.productName,
                            productVariantId = line.productVariantId,
                            productVariantName = line.productVariantName,
                            productVariantSku = line.productVariantSku,
                            quantity = line.quantity,
                            amount = line.amount,
                        )
                    },
                )
            },
            productProfitability = dto.productProfitability.map {
                ProductProfitabilityReportRowResponse(
                    productId = it.productId,
                    productName = it.productName,
                    purchasedQuantity = it.purchasedQuantity,
                    purchaseAmount = it.purchaseAmount.takeIf { includeCompanyCost },
                    internalSupplyQuantity = it.internalSupplyQuantity,
                    internalSupplyAmount = it.internalSupplyAmount,
                    salesQuantity = it.salesQuantity,
                    salesAmount = it.salesAmount,
                    companyProfit = it.companyProfit.takeIf { includeCompanyCost },
                    salesRepProfit = it.salesRepProfit,
                    totalProfit = it.totalProfit.takeIf { includeCompanyCost },
                )
            },
        )
    }
}

data class SupplierPurchaseReportRowResponse(
    val supplierId: UUID,
    val supplierName: String,
    val purchaseType: String,
    val quantity: Long,
    val amount: BigDecimal?,
)

data class PurchaserPurchaseReportRowResponse(
    val purchaserUserId: UUID,
    val purchaserName: String,
    val purchaseType: String,
    val quantity: Long,
    val amount: BigDecimal?,
)

data class InternalSupplyReportRowResponse(
    val salesRepUserId: UUID,
    val salesRepName: String,
    val quantity: Long,
    val amount: BigDecimal,
    val productLines: List<InternalSupplyProductLineReportResponse>,
)

data class InternalSupplyProductLineReportResponse(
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

data class ProductProfitabilityReportRowResponse(
    val productId: UUID,
    val productName: String,
    val purchasedQuantity: Long,
    val purchaseAmount: BigDecimal?,
    val internalSupplyQuantity: Long,
    val internalSupplyAmount: BigDecimal,
    val salesQuantity: Long,
    val salesAmount: BigDecimal,
    val companyProfit: BigDecimal?,
    val salesRepProfit: BigDecimal,
    val totalProfit: BigDecimal?,
)
