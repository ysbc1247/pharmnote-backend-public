package com.pharmacy.backend.courier.controller.response

import com.pharmacy.backend.courier.dto.CourierRequestDetailDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CourierRequestDetailResponse(
    val id: UUID,
    val productVariantId: UUID,
    val productCode: String?,
    val productName: String?,
    val variantName: String?,
    val supplierProductMappingId: UUID?,
    val supplierProductCode: String?,
    val requestedQuantity: Int,
    val shippedQuantity: Int,
    val shortageQuantity: Int,
    val saleUnitPrice: BigDecimal,
    val recommendedSalePrice: BigDecimal,
    val recommendedPriceSourceType: String,
    val recommendedPriceSourceId: UUID?,
    val priceChangeReason: String?,
    val recommendedPriceReferenceDate: java.time.LocalDate? = null,
    val priceOverriddenByUserId: UUID? = null,
    val priceOverriddenAt: Instant? = null,
    val priceProvenanceRefreshRequired: Boolean = false,
    val purchaseUnitPrice: BigDecimal?,
    val requestedPurchaseUnitPrice: BigDecimal?,
    val currentPurchaseUnitPrice: BigDecimal?,
    val purchasePriceAdjustmentReason: String?,
    val purchasePriceAdjustedAt: Instant?,
    val requestLineMemo: String?,
    val supplierLineMemo: String?,
    val status: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val sourceOrderRequestId: UUID? = null,
) {
    companion object {
        fun from(dto: CourierRequestDetailDto): CourierRequestDetailResponse =
            CourierRequestDetailResponse(
                id = dto.id,
                productVariantId = dto.productVariantId,
                productCode = dto.productCode,
                productName = dto.productName,
                variantName = dto.variantName,
                supplierProductMappingId = dto.supplierProductMappingId,
                supplierProductCode = dto.supplierProductCode,
                requestedQuantity = dto.requestedQuantity,
                shippedQuantity = dto.shippedQuantity,
                shortageQuantity = dto.shortageQuantity,
                saleUnitPrice = dto.saleUnitPriceSnapshot,
                recommendedSalePrice = dto.recommendedSalePrice,
                recommendedPriceSourceType = dto.recommendedPriceSourceType,
                recommendedPriceSourceId = dto.recommendedPriceSourceId,
                priceChangeReason = dto.priceChangeReason,
                sourceOrderRequestId = dto.sourceOrderRequestId,
                recommendedPriceReferenceDate = dto.recommendedPriceReferenceDate,
                priceOverriddenByUserId = dto.priceOverriddenByUserId,
                priceOverriddenAt = dto.priceOverriddenAt,
                priceProvenanceRefreshRequired = dto.priceProvenanceRefreshRequired,
                purchaseUnitPrice = dto.purchaseUnitPriceSnapshot,
                requestedPurchaseUnitPrice = dto.requestedPurchaseUnitPrice,
                currentPurchaseUnitPrice = dto.currentPurchaseUnitPrice,
                purchasePriceAdjustmentReason = dto.purchasePriceAdjustmentReason,
                purchasePriceAdjustedAt = dto.purchasePriceAdjustedAt,
                requestLineMemo = dto.requestLineMemo,
                supplierLineMemo = dto.supplierLineMemo,
                status = dto.status,
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt,
            )
    }
}
