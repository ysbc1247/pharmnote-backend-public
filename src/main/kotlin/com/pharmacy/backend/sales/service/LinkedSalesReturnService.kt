package com.pharmacy.backend.sales.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.Instant
import java.util.UUID

@Service
class LinkedSalesReturnService(
    private val details: SalesTransactionDetailRepository,
    private val headers: SalesTransactionHeaderRepository,
) {
    fun returned(tenantId: UUID, ids: Collection<UUID>): Map<UUID, Long> =
        ids.distinct().chunked(100).flatMap { details.returnedQuantities(tenantId, it) }
            .associate { it.getOriginalId() to it.getQuantity() }

    fun originals(tenantId: UUID, accountId: UUID, requests: List<LinkedReturnRequest>, lock: Boolean): Map<UUID, LinkedReturnOriginal> {
        if (requests.isEmpty()) return emptyMap()
        val ids = requests.map { it.originalId }.toSet()
        val found = ids.chunked(100).flatMap { details.findAllByTenantIdAndIdIn(tenantId, it) }.associateBy { it.id }
        if (found.keys != ids) throw BusinessException(ErrorCode.SALES_TRANSACTION_NOT_FOUND)
        val headerIds = found.values.map { it.salesTransactionId }.distinct().sorted()
        val originalHeaders = headerIds.chunked(100).flatMap {
            if (lock) headers.findAllForUpdate(tenantId, it) else headers.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        if (originalHeaders.keys != headerIds.toSet()) throw BusinessException(ErrorCode.SALES_TRANSACTION_NOT_FOUND)
        val returned = found.keys.chunked(100).flatMap { details.returnedQuantities(tenantId, it) }.associateBy { it.getOriginalId() }
        requests.groupBy { it.originalId }.forEach { (id, rows) ->
            val original = found.getValue(id)
            val header = originalHeaders.getValue(original.salesTransactionId)
            if (header.accountId != accountId || header.status != "posted" || header.originalTransactionId != null ||
                original.lineType != "sale" || rows.any { it.productVariantId != original.productVariantId || it.quantity <= 0 } ||
                rows.sumOf { it.quantity.toLong() } > original.quantity.toLong() - (returned[id]?.getQuantity() ?: 0L)) {
                throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            }
        }
        return found.mapValues { (id, detail) -> LinkedReturnOriginal(detail, returned[id]?.getQuantity() ?: 0,
            returned[id]?.getAmount() ?: BigDecimal.ZERO, returned[id]?.getCostAmount() ?: BigDecimal.ZERO,
            returned[id]?.getInternalAmount() ?: BigDecimal.ZERO,
            originalHeaders.getValue(detail.salesTransactionId).transactionAt.atZone(java.time.ZoneOffset.UTC).toLocalDate()) }
    }

    fun amount(resolved: LinkedReturnOriginal, quantity: Int): BigDecimal = resolved.detail.amount
        .multiply((resolved.returnedQuantity + quantity).toBigDecimal())
        .divide(resolved.detail.quantity.toBigDecimal(), 0, RoundingMode.HALF_UP)
        .subtract(resolved.returnedAmount).negate()

    fun snapshot(resolved: LinkedReturnOriginal, id: UUID, headerId: UUID, quantity: Int,
        reason: String?, now: Instant, visitDetailId: UUID? = null, memo: String? = null): SalesTransactionDetailEntity {
        val original = resolved.detail
        fun negative(value: BigDecimal, alreadyReturned: BigDecimal, scale: Int = 0) = value
            .multiply((resolved.returnedQuantity + quantity).toBigDecimal())
            .divide(original.quantity.toBigDecimal(), scale, RoundingMode.HALF_UP)
            .subtract(alreadyReturned).negate()
        val amount = amount(resolved, quantity)
        val cost = negative(original.costAmount, resolved.returnedCost, if (original.costAmount.stripTrailingZeros().scale() > 0) 4 else 0)
        val internal = negative(original.internalSupplyAmount, resolved.returnedInternal)
        return SalesTransactionDetailEntity(
            id = id, tenantId = original.tenantId, salesTransactionId = headerId,
            productVariantId = original.productVariantId, lineType = "return", quantity = quantity,
            unitPriceSnapshot = original.unitPriceSnapshot, amount = amount,
            unitCostSnapshot = original.unitCostSnapshot, dispatchUnitPriceSnapshot = original.dispatchUnitPriceSnapshot,
            costAmount = cost, createdAt = now,
            sourceVisitSessionDetailId = visitDetailId,
            purchaseUnitPriceSnapshot = original.purchaseUnitPriceSnapshot,
            defaultSalePriceSnapshot = original.defaultSalePriceSnapshot,
            recommendedRetailPriceSnapshot = original.recommendedRetailPriceSnapshot,
            recommendedSaleUnitPriceSnapshot = original.recommendedSaleUnitPriceSnapshot,
            priceSourceType = "original_sale", priceSourceId = original.id,
            priceReferenceDate = resolved.businessDate,
            internalSupplyCostUnitSnapshot = original.internalSupplyCostUnitSnapshot,
            internalSupplyAmount = internal, companyMarginAmount = (internal - cost).setScale(0, RoundingMode.HALF_UP),
            repMarginAmount = amount - internal, totalMarginAmount = (amount - cost).setScale(0, RoundingMode.HALF_UP),
            originalSalesTransactionDetailId = original.id, returnReasonCode = reason, memo = memo,
        )
    }
}

data class LinkedReturnRequest(val originalId: UUID, val productVariantId: UUID, val quantity: Int)

data class LinkedReturnOriginal(val detail: SalesTransactionDetailEntity, val returnedQuantity: Long,
    val returnedAmount: BigDecimal, val returnedCost: BigDecimal, val returnedInternal: BigDecimal, val businessDate: LocalDate)
