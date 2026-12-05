package com.pharmacy.backend.dashboard.repository

import com.pharmacy.backend.account.entity.AccountEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface DashboardQueryRepository : JpaRepository<AccountEntity, UUID> {

    @Query(
        value = """
            SELECT
                COALESCE((
                    SELECT SUM(balance.quantity)
                    FROM stock_balance balance
                    WHERE balance.tenant_id = :tenantId
                ), 0)::BIGINT AS "inventoryQuantity",
                COALESCE((
                    SELECT SUM(balance.quantity * balance.average_company_cost)
                    FROM stock_balance balance
                    WHERE balance.tenant_id = :tenantId
                ), 0) AS "inventoryValue",
                COALESCE((
                    SELECT SUM(account.current_receivable_amount_cache)
                    FROM account account
                    WHERE account.tenant_id = :tenantId
                ), 0) AS "receivableBalance",
                COALESCE((
                    SELECT SUM(
                        CASE
                            WHEN sale.reversal_of_sales_transaction_id IS NULL
                                THEN sale.net_sales_amount
                            ELSE -sale.net_sales_amount
                        END
                    )
                    FROM sales_transaction_header sale
                    WHERE sale.tenant_id = :tenantId
                      AND sale.status IN ('posted', 'reversed')
                ), 0) AS "salesTotal",
                COALESCE((
                    SELECT SUM(
                        CASE
                            WHEN purchase.reversal_of_purchase_transaction_id IS NULL
                                THEN purchase.total_purchase_amount
                            ELSE -purchase.total_purchase_amount
                        END
                    )
                    FROM purchase_transaction_header purchase
                    WHERE purchase.tenant_id = :tenantId
                      AND purchase.status IN ('posted', 'reversed')
                ), 0) AS "purchaseTotal",
                (
                    SELECT COUNT(*)
                    FROM restock_backorder request
                    WHERE request.tenant_id = :tenantId
                      AND request.status IN ('open', 'partially_fulfilled')
                )::BIGINT AS "openOrderCount",
                (
                    SELECT COUNT(*)
                    FROM courier_request_header request
                    WHERE request.tenant_id = :tenantId
                      AND request.request_status IN ('requested', 'in_review', 'revision_requested')
                )::BIGINT AS "pendingCourierCount"
        """,
        nativeQuery = true,
    )
    fun getAdminAggregate(
        @Param("tenantId") tenantId: UUID,
    ): DashboardAggregateProjection

    @Query(
        value = """
            SELECT
                COALESCE((
                    SELECT SUM(balance.quantity)
                    FROM stock_balance balance
                    JOIN stock_location location
                      ON location.tenant_id = balance.tenant_id
                     AND location.stock_location_id = balance.stock_location_id
                    WHERE balance.tenant_id = :tenantId
                      AND location.owner_user_id = :userId
                ), 0)::BIGINT AS "inventoryQuantity",
                COALESCE((
                    SELECT SUM(balance.quantity * balance.average_company_cost)
                    FROM stock_balance balance
                    JOIN stock_location location
                      ON location.tenant_id = balance.tenant_id
                     AND location.stock_location_id = balance.stock_location_id
                    WHERE balance.tenant_id = :tenantId
                      AND location.owner_user_id = :userId
                ), 0) AS "inventoryValue",
                COALESCE((
                    SELECT SUM(account.current_receivable_amount_cache)
                    FROM account account
                    WHERE account.tenant_id = :tenantId
                      AND account.current_owner_user_id = :userId
                ), 0) AS "receivableBalance",
                COALESCE((
                    SELECT SUM(
                        CASE
                            WHEN sale.reversal_of_sales_transaction_id IS NULL
                                THEN sale.net_sales_amount
                            ELSE -sale.net_sales_amount
                        END
                    )
                    FROM sales_transaction_header sale
                    WHERE sale.tenant_id = :tenantId
                      AND sale.owner_user_id = :userId
                      AND sale.status IN ('posted', 'reversed')
                ), 0) AS "salesTotal",
                0::NUMERIC AS "purchaseTotal",
                (
                    SELECT COUNT(*)
                    FROM restock_backorder request
                    JOIN account account
                      ON account.tenant_id = request.tenant_id
                     AND account.account_id = request.account_id
                    WHERE request.tenant_id = :tenantId
                      AND account.current_owner_user_id = :userId
                      AND request.status IN ('open', 'partially_fulfilled')
                )::BIGINT AS "openOrderCount",
                (
                    SELECT COUNT(*)
                    FROM courier_request_header request
                    WHERE request.tenant_id = :tenantId
                      AND request.requested_by_user_id = :userId
                      AND request.request_status IN ('requested', 'in_review', 'revision_requested')
                )::BIGINT AS "pendingCourierCount"
        """,
        nativeQuery = true,
    )
    fun getSalesAggregate(
        @Param("tenantId") tenantId: UUID,
        @Param("userId") userId: UUID,
    ): DashboardAggregateProjection
}
