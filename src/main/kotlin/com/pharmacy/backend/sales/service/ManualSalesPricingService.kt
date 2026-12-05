package com.pharmacy.backend.sales.service

import com.pharmacy.backend.account.repository.AccountProductMappingRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.inventory.repository.StockBalanceRepository
import com.pharmacy.backend.sales.dto.ManualSalesDraftRequest
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.repository.ManualSalesPriceRepository
import com.pharmacy.backend.sales.repository.ManualPriceCandidate
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.util.UUID

@Service
class ManualSalesPricingService(
    private val variants: ProductVariantRepository,
    private val products: ProductRepository,
    private val prices: ProductPriceRepository,
    private val mappings: AccountProductMappingRepository,
    private val stock: StockBalanceRepository,
    private val recent: ManualSalesPriceRepository,
    private val returns: LinkedSalesReturnService,
    private val clock: Clock,
) {
    fun build(actor: ActorDto, request: ManualSalesDraftRequest, headerId: UUID, locationId: UUID, lock: Boolean): List<SalesTransactionDetailEntity> {
        val inputs = request.lines
        if (inputs.isEmpty() || inputs.size > 100 || inputs.any { it.quantity <= 0 || it.lineAction !in setOf("sale", "return", "sample") } ||
            inputs.map { Triple(it.productVariantId, it.lineAction, it.originalSalesTransactionDetailId) }.distinct().size != inputs.size ||
            (inputs.any { it.lineAction == "sample" } && inputs.any { it.lineAction != "sample" })) invalid()
        val variantIds = inputs.map { it.productVariantId }.toSet()
        val variantMap = variants.findAllByTenantIdAndIdIn(actor.tenantId, variantIds).associateBy { it.id }
        if (variantMap.keys != variantIds) throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        val productIds = variantMap.values.map { it.productId }.toSet()
        val productMap = products.findAllByTenantIdAndIdIn(actor.tenantId, productIds).associateBy { it.id }
        val priceMap = prices.findAllEffectivePrices(actor.tenantId, productIds, request.businessDate, "default_sale")
            .groupBy { it.productId }.mapValues { (_, rows) -> rows.maxBy { it.effectiveFrom } }
        val mappingMap = mappings.findAllByTenantIdAndAccountIdAndProductIdIn(actor.tenantId, request.accountId, productIds)
            .filter { it.status == "active" && (it.accountSalePriceEffectiveFrom == null || it.accountSalePriceEffectiveFrom!! <= request.businessDate) }
            .associateBy { it.productId }
        val recentMap = recent.recent(actor.tenantId, request.accountId, productIds, request.businessDate)
        val originals = returns.originals(actor.tenantId, request.accountId, inputs.mapNotNull { line ->
            line.originalSalesTransactionDetailId?.let { LinkedReturnRequest(it, line.productVariantId, line.quantity) }
        }, lock)
        val stockMap = (if (lock) stock.findAllForUpdate(actor.tenantId, locationId, variantIds)
            else stock.findAllByTenantIdAndStockLocationIdAndProductVariantIdIn(actor.tenantId, locationId, variantIds)).associateBy { it.productVariantId }
        val now = clock.instant()
        return inputs.map { line ->
            val variant = variantMap.getValue(line.productVariantId)
            if (line.quantity % variant.salesIncrementQuantity.coerceAtLeast(1) != 0) invalid()
            if (line.lineAction != "return" && (!variant.active || productMap[variant.productId]?.status != "active")) invalid()
            if (line.lineAction == "return" && (line.returnReasonCode.isNullOrBlank() ||
                    (line.originalSalesTransactionDetailId == null && line.unlinkedReturnReason.isNullOrBlank()))) invalid()
            if (line.lineAction != "return" && line.originalSalesTransactionDetailId != null) invalid()
            val id = UUID.randomUUID()
            if (line.originalSalesTransactionDetailId != null) {
                val original = originals.getValue(line.originalSalesTransactionDetailId)
                if (line.unitPrice != null && line.unitPrice.compareTo(original.detail.unitPriceSnapshot) != 0) invalid()
                return@map returns.snapshot(original, id, headerId, line.quantity, line.returnReasonCode, now, memo = line.memo)
            }
            val price = priceMap[variant.productId] ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_PRICE_NOT_AVAILABLE)
            val candidates = buildList {
                add(ManualPriceCandidate("product_price", price.id, price.defaultAccountSalePrice, price.effectiveFrom, 1))
                recentMap[variant.productId]?.let(::add)
                if (line.lineAction != "return") mappingMap[variant.productId]?.let { mapping ->
                    mapping.accountDefaultPrice?.let { value -> add(ManualPriceCandidate("account_product_mapping", mapping.id,
                        value, mapping.accountSalePriceEffectiveFrom ?: request.businessDate, 2)) }
                }
            }
            val recommendation = candidates.maxWith(compareBy<ManualPriceCandidate> { it.price }.thenBy { it.date }.thenBy { it.priority })
            val actual = line.unitPrice ?: if (line.lineAction == "sample") BigDecimal.ZERO else recommendation.price
            if (actual.scale() > 4 || actual.precision() - actual.scale() > 14 ||
                (line.lineAction == "sample" && actual.signum() != 0) || (line.lineAction != "sample" && actual.signum() <= 0)) invalid()
            val overridden = line.lineAction != "sample" && actual.compareTo(recommendation.price) != 0
            if (overridden && line.priceOverrideReason.isNullOrBlank()) invalid()
            val balance = stockMap[line.productVariantId]
            if (line.lineAction != "return" && (balance == null || balance.quantity < line.quantity)) throw BusinessException(ErrorCode.INSUFFICIENT_STOCK)
            val companyCost = balance?.averageCompanyCost ?: BigDecimal.ZERO
            val internalCost = balance?.averageInternalSupplyCost ?: price.dispatchUnitPrice
            val sign = if (line.lineAction == "return") -1 else 1
            val qty = line.quantity.toBigDecimal()
            val amount = actual.multiply(qty).setScale(0, RoundingMode.HALF_UP).multiply(sign.toBigDecimal())
            val costAmount = companyCost.multiply(qty).setScale(0, RoundingMode.HALF_UP).multiply(sign.toBigDecimal())
            val internalAmount = internalCost.multiply(qty).setScale(0, RoundingMode.HALF_UP).multiply(sign.toBigDecimal())
            SalesTransactionDetailEntity(id, actor.tenantId, headerId, line.productVariantId, line.lineAction, line.quantity,
                actual, amount, companyCost, price.dispatchUnitPrice, costAmount, now,
                purchaseUnitPriceSnapshot = companyCost, defaultSalePriceSnapshot = price.defaultAccountSalePrice,
                recommendedRetailPriceSnapshot = price.recommendedRetailPrice,
                recommendedSaleUnitPriceSnapshot = recommendation.price, priceSourceType = recommendation.type,
                priceSourceId = recommendation.id, priceReferenceDate = recommendation.date,
                priceOverrideReason = line.priceOverrideReason?.trim().takeIf { overridden },
                priceOverriddenByUserId = actor.userId.takeIf { overridden }, priceOverriddenAt = now.takeIf { overridden },
                internalSupplyCostUnitSnapshot = internalCost, internalSupplyAmount = internalAmount,
                companyMarginAmount = (internalAmount - costAmount).setScale(0, RoundingMode.HALF_UP),
                repMarginAmount = amount - internalAmount,
                totalMarginAmount = (amount - costAmount).setScale(0, RoundingMode.HALF_UP),
                returnReasonCode = line.returnReasonCode, unlinkedReturnReason = line.unlinkedReturnReason, memo = line.memo)
        }
    }
    private fun invalid(): Nothing = throw BusinessException(ErrorCode.VALIDATION_FAILED)
}

