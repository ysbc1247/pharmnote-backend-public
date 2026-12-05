package com.pharmacy.backend.account.service

import com.pharmacy.backend.account.repository.AccountProductMappingRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RecommendedSalePriceService(
    private val accountProductMappingRepository: AccountProductMappingRepository,
    private val productRepository: ProductRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val tenantService: TenantService,
    private val clock: Clock,
    private val manualSalesPriceRepository: com.pharmacy.backend.sales.repository.ManualSalesPriceRepository,
) {

    @Transactional(readOnly = true)
    fun resolve(
        tenantId: UUID,
        accountId: UUID,
        productIds: Collection<UUID>,
        includeAccountMapping: Boolean = true,
    ): Map<UUID, RecommendedSalePriceResolution> {
        if (productIds.isEmpty()) return emptyMap()
        val distinctProductIds = productIds.toSet()
        val products = distinctProductIds.chunked(100).flatMap { productRepository.findAllByTenantIdAndIdIn(tenantId, it) }
            .associateBy { it.id }
        if (products.keys != distinctProductIds) {
            throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        }
        val zoneId = ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)
        val today = LocalDate.now(clock.withZone(zoneId))
        val accountMappings = distinctProductIds.chunked(100).flatMap {
            accountProductMappingRepository.findAllByTenantIdAndAccountIdAndProductIdIn(tenantId, accountId, it)
        }.filter { includeAccountMapping && it.status == ACTIVE &&
            it.accountSalePriceEffectiveFrom?.let { date -> !date.isAfter(today) } == true }
            .associateBy { it.productId }
        val recentSales = distinctProductIds.chunked(100).flatMap {
            manualSalesPriceRepository.recent(tenantId, accountId, it, today).entries
        }.associate { it.key to it.value }
        val productPrices = distinctProductIds.chunked(100).flatMap {
            productPriceRepository.findAllEffectivePrices(tenantId, it, today, DEFAULT_SALE_PRICE)
        }.groupBy { it.productId }
            .mapValues { (_, prices) -> prices.maxBy { it.effectiveFrom } }

        return distinctProductIds.associateWith { productId ->
            val candidates = buildList {
                recentSales[productId]?.let { recent ->
                    add(
                        RecommendedSalePriceCandidate(
                            sourceType = RECENT_ACTUAL_SALE,
                            sourceId = recent.id,
                            price = recent.price,
                            referenceDate = recent.date,
                        ),
                    )
                }
                accountMappings[productId]?.let { mapping ->
                    mapping.accountDefaultPrice?.takeIf { it.signum() > 0 }
                        ?.let { accountPrice ->
                            add(
                                RecommendedSalePriceCandidate(
                                    sourceType = ACCOUNT_PRODUCT_MAPPING,
                                    sourceId = mapping.id,
                                    price = accountPrice,
                                    referenceDate = mapping.accountSalePriceEffectiveFrom
                                        ?: mapping.updatedAt.atZone(zoneId).toLocalDate(),
                                ),
                            )
                        }
                }
                productPrices[productId]?.let { price ->
                    add(
                        RecommendedSalePriceCandidate(
                            sourceType = PRODUCT_PRICE,
                            sourceId = price.id,
                            price = price.defaultAccountSalePrice,
                            referenceDate = price.effectiveFrom,
                        ),
                    )
                }
            }
            val selected = candidates.maxWithOrNull(
                compareBy<RecommendedSalePriceCandidate> { it.price }
                    .thenBy { it.referenceDate }
                    .thenBy { SOURCE_PRIORITY.getValue(it.sourceType) },
            )
                ?: throw BusinessException(ErrorCode.SALE_PRICE_NOT_AVAILABLE)
            RecommendedSalePriceResolution(
                productId = productId,
                recommendedPrice = selected.price,
                sourceType = selected.sourceType,
                sourceId = selected.sourceId,
                referenceDate = selected.referenceDate,
                candidates = candidates.sortedWith(
                    compareByDescending<RecommendedSalePriceCandidate> { it.price }
                        .thenByDescending { it.referenceDate }
                        .thenByDescending { SOURCE_PRIORITY.getValue(it.sourceType) },
                ),
            )
        }
    }

    companion object {
        const val RECENT_ACTUAL_SALE = "recent_actual_sale"
        const val ACCOUNT_PRODUCT_MAPPING = "account_product_mapping"
        const val PRODUCT_PRICE = "product_price"
        const val PRODUCT_DEFAULT = "product_default"
        private const val DEFAULT_SALE_PRICE = "default_sale"
        private const val ACTIVE = "active"
        private val SOURCE_PRIORITY = mapOf(
            RECENT_ACTUAL_SALE to 4,
            ACCOUNT_PRODUCT_MAPPING to 3,
            PRODUCT_PRICE to 2,
            PRODUCT_DEFAULT to 1,
        )
    }
}

data class RecommendedSalePriceResolution(
    val productId: UUID,
    val recommendedPrice: BigDecimal,
    val sourceType: String,
    val sourceId: UUID,
    val referenceDate: LocalDate,
    val candidates: List<RecommendedSalePriceCandidate>,
)

data class RecommendedSalePriceCandidate(
    val sourceType: String,
    val sourceId: UUID,
    val price: BigDecimal,
    val referenceDate: LocalDate,
)
