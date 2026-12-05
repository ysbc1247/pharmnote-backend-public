package com.pharmacy.backend.sales.repository

import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface SalesTransactionDetailRepository :
    JpaRepository<SalesTransactionDetailEntity, UUID> {
    fun findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(
        tenantId: UUID,
        salesTransactionId: UUID,
    ): List<SalesTransactionDetailEntity>

    fun findAllByTenantIdAndSalesTransactionIdInOrderBySalesTransactionIdAscCreatedAtAsc(
        tenantId: UUID,
        salesTransactionIds: Collection<UUID>,
    ): List<SalesTransactionDetailEntity>

    fun findByTenantIdAndId(tenantId: UUID, id: UUID): SalesTransactionDetailEntity?
    fun findAllByTenantIdAndIdIn(tenantId: UUID, ids: Collection<UUID>): List<SalesTransactionDetailEntity>

    @Query(value = """
        SELECT d.original_sales_transaction_detail_id AS "originalId", SUM(d.quantity) AS "quantity",
            -SUM(d.signed_line_amount) AS "amount", -SUM(d.company_cost_amount) AS "costAmount",
            -SUM(d.internal_supply_amount) AS "internalAmount"
        FROM sales_transaction_detail d JOIN sales_transaction_header h
          ON h.tenant_id = d.tenant_id AND h.sales_transaction_id = d.sales_transaction_id
        WHERE d.tenant_id = :tenantId AND d.original_sales_transaction_detail_id IN (:ids)
          AND d.line_action = 'return' AND h.status = 'posted'
          AND h.reversal_of_sales_transaction_id IS NULL
        GROUP BY d.original_sales_transaction_detail_id
    """, nativeQuery = true)
    fun returnedQuantities(tenantId: UUID, ids: Collection<UUID>): List<ReturnedQuantityProjection>

    @Query(
        value = """
            SELECT DISTINCT ON (detail.product_variant_id)
                detail.product_variant_id AS "productVariantId",
                detail.company_cost_unit_snapshot AS "unitCost"
            FROM sales_transaction_detail detail
            JOIN sales_transaction_header header
              ON header.tenant_id = detail.tenant_id
             AND header.sales_transaction_id = detail.sales_transaction_id
            WHERE header.tenant_id = :tenantId
              AND header.account_id = :accountId
              AND detail.product_variant_id IN (:productVariantIds)
              AND header.status = 'posted'
              AND detail.line_action = 'sale'
            ORDER BY
                detail.product_variant_id,
                header.sales_transaction_date DESC,
                detail.sales_transaction_detail_id DESC
        """,
        nativeQuery = true,
    )
    fun findRecentPostedSaleCosts(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("productVariantIds") productVariantIds: Collection<UUID>,
    ): List<RecentSaleCostProjection>
}

interface ReturnedQuantityProjection {
    fun getOriginalId(): UUID
    fun getQuantity(): Long
    fun getAmount(): java.math.BigDecimal
    fun getCostAmount(): java.math.BigDecimal
    fun getInternalAmount(): java.math.BigDecimal
}
