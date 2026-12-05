package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.entity.ProductPriceEntity
import java.time.LocalDate
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ProductPriceRepository : JpaRepository<ProductPriceEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): ProductPriceEntity?

    @Query(
        value = """
            SELECT EXISTS (
                SELECT 1 FROM internal_supply_detail
                WHERE tenant_id = :tenantId AND product_price_id = :priceId
                UNION ALL
                SELECT 1 FROM purchase_transaction_detail
                WHERE tenant_id = :tenantId AND dispatch_product_price_id = :priceId
                UNION ALL
                SELECT 1 FROM sales_transaction_detail
                WHERE tenant_id = :tenantId AND price_source_id = :priceId
                  AND price_source_type IN ('product_default', 'product_price')
                UNION ALL
                SELECT 1 FROM visit_session_detail
                WHERE tenant_id = :tenantId AND recommended_price_source_id = :priceId
                  AND recommended_price_source_type IN ('product_default', 'product_price')
                UNION ALL
                SELECT 1 FROM courier_request_detail
                WHERE tenant_id = :tenantId AND recommended_price_source_id = :priceId
                  AND recommended_price_source_type IN ('product_default', 'product_price')
            )
        """,
        nativeQuery = true,
    )
    fun hasReferences(
        @Param("tenantId") tenantId: UUID,
        @Param("priceId") priceId: UUID,
    ): Boolean

    fun findAllByTenantIdAndProductIdOrderByEffectiveFromDesc(
        tenantId: UUID,
        productId: UUID,
    ): List<ProductPriceEntity>

    fun findByTenantIdAndProductIdAndEffectiveFrom(
        tenantId: UUID,
        productId: UUID,
        effectiveFrom: LocalDate,
    ): ProductPriceEntity?

    @Query(
        """
        SELECT price
        FROM ProductPriceEntity price
        WHERE price.tenantId = :tenantId
          AND price.productId = :productId
          AND :priceType IS NOT NULL
          AND price.effectiveFrom <= :effectiveOn
          AND (price.effectiveTo IS NULL OR price.effectiveTo >= :effectiveOn)
        ORDER BY price.effectiveFrom DESC
        LIMIT 1
        """,
    )
    fun findEffectivePrice(
        @Param("tenantId") tenantId: UUID,
        @Param("productId") productId: UUID,
        @Param("effectiveOn") effectiveOn: LocalDate,
        @Param("priceType") priceType: String,
    ): ProductPriceEntity?

    @Query(
        """
        SELECT price
        FROM ProductPriceEntity price
        WHERE price.tenantId = :tenantId
          AND price.productId IN :productIds
          AND :priceType IS NOT NULL
          AND price.effectiveFrom <= :effectiveOn
          AND (price.effectiveTo IS NULL OR price.effectiveTo >= :effectiveOn)
        """,
    )
    fun findAllEffectivePrices(
        @Param("tenantId") tenantId: UUID,
        @Param("productIds") productIds: Collection<UUID>,
        @Param("effectiveOn") effectiveOn: LocalDate,
        @Param("priceType") priceType: String,
    ): List<ProductPriceEntity>

    @Query(
        value = """
            SELECT
                detail.actual_account_sale_price AS price,
                header.sales_transaction_date::timestamptz AS transactionAt
            FROM sales_transaction_detail detail
            JOIN sales_transaction_header header
              ON header.tenant_id = detail.tenant_id
             AND header.sales_transaction_id = detail.sales_transaction_id
            JOIN product_variant variant
              ON variant.tenant_id = detail.tenant_id
             AND variant.product_variant_id = detail.product_variant_id
            WHERE header.tenant_id = :tenantId
              AND header.account_id = :accountId
              AND variant.product_id = :productId
              AND header.status = 'posted'
              AND header.sales_transaction_type IN ('sale', 'sale_return')
              AND detail.line_action = 'sale'
            ORDER BY header.sales_transaction_date DESC, detail.sales_transaction_detail_id DESC
            LIMIT 1
        """,
        nativeQuery = true,
    )
    fun findRecentPostedSalePrice(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("productId") productId: UUID,
    ): RecentSalePriceProjection?

    @Query(
        value = """
            SELECT DISTINCT ON (variant.product_id)
                variant.product_id AS productId,
                detail.actual_account_sale_price AS price,
                header.sales_transaction_date::timestamptz AS transactionAt
            FROM sales_transaction_detail detail
            JOIN sales_transaction_header header
              ON header.tenant_id = detail.tenant_id
             AND header.sales_transaction_id = detail.sales_transaction_id
            JOIN product_variant variant
              ON variant.tenant_id = detail.tenant_id
             AND variant.product_variant_id = detail.product_variant_id
            WHERE header.tenant_id = :tenantId
              AND header.account_id = :accountId
              AND variant.product_id IN (:productIds)
              AND header.status = 'posted'
              AND header.sales_transaction_type IN ('sale', 'sale_return')
              AND detail.line_action = 'sale'
            ORDER BY
                variant.product_id,
                header.sales_transaction_date DESC,
                detail.sales_transaction_detail_id DESC
        """,
        nativeQuery = true,
    )
    fun findRecentPostedSalePrices(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("productIds") productIds: Collection<UUID>,
    ): List<RecentProductSalePriceProjection>
}
