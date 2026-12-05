package com.pharmacy.backend.inventory.count.controller.response

import com.pharmacy.backend.inventory.count.dto.InventoryCountBatchDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountLineSnapshotDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountProductDto
import com.pharmacy.backend.inventory.count.dto.InventoryCountVersionConflictDto
import com.pharmacy.backend.inventory.count.dto.OpeningCostSource
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class InventoryCountProductResponse(
    val productFamilyId: UUID?,
    val productFamilyName: String?,
    val productId: UUID,
    val productName: String,
    val productVariantId: UUID,
    val productVariantName: String,
    val productVariantDisplayOrder: Int,
    val productVariantSku: String?,
    val hasStockBalance: Boolean,
    val systemQuantity: Int,
    val stockVersion: Long,
    val initialCountConfirmed: Boolean,
    val averagePurchaseUnitCost: BigDecimal?,
    val suggestedOpeningUnitCost: BigDecimal?,
    val openingCostSource: OpeningCostSource?,
    val openingEligible: Boolean = false,
    val openingBlockedReason: String? = null,
    val productCategory: String? = null,
) {
    companion object {
        fun from(dto: InventoryCountProductDto) = InventoryCountProductResponse(
            productFamilyId = dto.productFamilyId,
            productFamilyName = dto.productFamilyName,
            productId = dto.productId,
            productName = dto.productName,
            productVariantId = dto.productVariantId,
            productVariantName = dto.productVariantName,
            productVariantDisplayOrder = dto.productVariantDisplayOrder,
            productVariantSku = dto.productVariantSku,
            hasStockBalance = dto.hasStockBalance,
            systemQuantity = dto.systemQuantity,
            stockVersion = dto.stockVersion,
            initialCountConfirmed = dto.initialCountConfirmed,
            averagePurchaseUnitCost = dto.averagePurchaseUnitCost,
            suggestedOpeningUnitCost = dto.suggestedOpeningUnitCost,
            openingCostSource = dto.openingCostSource,
            openingEligible = dto.openingEligible,
            openingBlockedReason = dto.openingBlockedReason,
            productCategory = dto.productCategory,
        )
    }
}

data class InventoryCountBatchResponse(
    val batchId: UUID,
    val stockLocationId: UUID,
    val stockLocationType: String,
    val stockLocationName: String,
    val operationType: String,
    val confirmedLineCount: Int,
    val changedLineCount: Int,
    val postedAt: Instant,
    val actorUserId: UUID,
    val note: String?,
    val lines: List<InventoryCountLineResponse>?,
) {
    companion object {
        fun from(dto: InventoryCountBatchDto, includeLines: Boolean) = InventoryCountBatchResponse(
            batchId = dto.batchId,
            stockLocationId = dto.stockLocationId,
            stockLocationType = dto.stockLocationType,
            stockLocationName = dto.stockLocationName,
            operationType = dto.operationType,
            confirmedLineCount = dto.confirmedLineCount,
            changedLineCount = dto.changedLineCount,
            postedAt = dto.postedAt,
            actorUserId = dto.actorUserId,
            note = dto.note,
            lines = dto.lines.takeIf { includeLines }?.map(InventoryCountLineResponse::from),
        )
    }
}

data class InventoryCountLineResponse(
    val productFamilyId: UUID?,
    val productFamilyName: String?,
    val productId: UUID,
    val productName: String,
    val productVariantId: UUID,
    val productVariantName: String,
    val productVariantSku: String?,
    val systemQuantityAtCount: Int,
    val countedQuantity: Int,
    val differenceQuantity: Int,
    val stockVersionAtCount: Long,
    val unitCostSnapshot: BigDecimal?,
) {
    companion object {
        fun from(dto: InventoryCountLineSnapshotDto) = InventoryCountLineResponse(
            productFamilyId = dto.productFamilyId,
            productFamilyName = dto.productFamilyName,
            productId = dto.productId,
            productName = dto.productName,
            productVariantId = dto.productVariantId,
            productVariantName = dto.productVariantName,
            productVariantSku = dto.productVariantSku,
            systemQuantityAtCount = dto.systemQuantityAtCount,
            countedQuantity = dto.countedQuantity,
            differenceQuantity = dto.differenceQuantity,
            stockVersionAtCount = dto.stockVersionAtCount,
            unitCostSnapshot = dto.unitCostSnapshot,
        )
    }
}

data class InventoryCountVersionConflictLineResponse(
    val productVariantId: UUID,
    val requestedStockVersion: Long,
    val currentStockVersion: Long,
    val currentQuantity: Int,
) {
    companion object {
        fun from(dto: InventoryCountVersionConflictDto) = InventoryCountVersionConflictLineResponse(
            productVariantId = dto.productVariantId,
            requestedStockVersion = dto.requestedStockVersion,
            currentStockVersion = dto.currentStockVersion,
            currentQuantity = dto.currentQuantity,
        )
    }
}

data class InventoryCountConflictResponse(
    val code: String,
    val message: String,
    val conflicts: List<InventoryCountVersionConflictLineResponse>,
    val correlationId: String,
    val retryable: Boolean,
    val occurredAt: Instant,
)
