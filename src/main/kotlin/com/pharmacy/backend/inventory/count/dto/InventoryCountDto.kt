package com.pharmacy.backend.inventory.count.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class InventoryCountProductDto(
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
)

enum class OpeningCostSource {
    STOCK_AVERAGE,
    SUPPLIER_PRICE,
}

data class InventoryCountLineCommandDto(
    val productVariantId: UUID,
    val countedQuantity: Int,
    val stockVersion: Long,
    val unitCostSnapshot: BigDecimal?,
)

data class InventoryCountCommandDto(
    val actor: ActorDto,
    val stockLocationId: UUID,
    val operationType: String,
    val idempotencyKey: String,
    val confirmedLines: List<InventoryCountLineCommandDto>,
    val note: String?,
)

data class InventoryCountLineSnapshotDto(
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
)

data class InventoryCountBatchDto(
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
    val lines: List<InventoryCountLineSnapshotDto> = emptyList(),
)

data class InventoryCountHistoryQueryDto(
    val actor: ActorDto,
    val locationType: String?,
    val stockLocationId: UUID?,
    val from: LocalDate?,
    val to: LocalDate?,
    val page: Int,
    val size: Int,
)

data class InventoryCountVersionConflictDto(
    val productVariantId: UUID,
    val requestedStockVersion: Long,
    val currentStockVersion: Long,
    val currentQuantity: Int,
)
