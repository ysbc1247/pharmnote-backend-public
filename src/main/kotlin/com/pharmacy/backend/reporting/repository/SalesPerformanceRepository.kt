package com.pharmacy.backend.reporting.repository

import com.pharmacy.backend.reporting.dto.SalesChannelAmountDto
import com.pharmacy.backend.reporting.dto.SalesPerformanceAggregateDto
import java.sql.Timestamp
import java.sql.Types
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class SalesPerformanceRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) {
    fun aggregate(
        tenantId: UUID,
        salesRepUserId: UUID?,
        from: Instant,
        to: Instant,
        fromDate: LocalDate,
        toDate: LocalDate,
        channel: String,
    ): SalesPerformanceAggregateDto = jdbc.queryForObject(
        """
        SELECT
            COALESCE((
                SELECT SUM(
                    (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                    * sale.gross_sale_amount
                )
                FROM sales_transaction_header sale
                WHERE sale.tenant_id = :tenantId
                  AND sale.sales_transaction_date >= :fromDate
                  AND sale.sales_transaction_date < :toDate
                  AND sale.status IN ('posted', 'reversed')
                  AND sale.sales_transaction_type IN ('sale', 'sale_return')
                  AND (
                    :channel = 'all'
                    OR :channel = ($CHANNEL_SQL)
                  )
                  AND (CAST(:salesRepUserId AS uuid) IS NULL OR sale.owner_user_id = CAST(:salesRepUserId AS uuid))
            ), 0) AS sales_amount,
            COALESCE((
                SELECT SUM(
                    (CASE WHEN payment.reversal_of_payment_id IS NULL THEN 1 ELSE -1 END)
                    * payment.payment_amount
                )
                FROM payment payment
                LEFT JOIN sales_transaction_header sale
                  ON sale.tenant_id = payment.tenant_id
                 AND sale.sales_transaction_id = payment.sales_transaction_id
                WHERE ${com.pharmacy.backend.payment.repository.PaymentReportScope.PREDICATE}
            ), 0) AS payment_amount,
            COALESCE((
                SELECT SUM(account.current_receivable_amount_cache)
                FROM account account
                WHERE account.tenant_id = :tenantId
                  AND (CAST(:salesRepUserId AS uuid) IS NULL OR account.current_owner_user_id = CAST(:salesRepUserId AS uuid))
            ), 0) AS receivable_balance,
            COALESCE((
                SELECT SUM(
                    (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                    * detail.rep_margin_amount
                )
                FROM sales_transaction_header sale
                JOIN sales_transaction_detail detail
                  ON detail.tenant_id = sale.tenant_id
                 AND detail.sales_transaction_id = sale.sales_transaction_id
                WHERE sale.tenant_id = :tenantId
                  AND sale.sales_transaction_date >= :fromDate
                  AND sale.sales_transaction_date < :toDate
                  AND sale.status IN ('posted', 'reversed')
                  AND sale.sales_transaction_type IN ('sale', 'sale_return', 'return')
                  AND (
                    :channel = 'all'
                    OR :channel = ($CHANNEL_SQL)
                  )
                  AND (CAST(:salesRepUserId AS uuid) IS NULL OR sale.owner_user_id = CAST(:salesRepUserId AS uuid))
            ), 0) AS sales_rep_profit,
            COALESCE((
                SELECT SUM(
                    (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                    * sale.return_amount
                )
                FROM sales_transaction_header sale
                WHERE sale.tenant_id = :tenantId
                  AND sale.sales_transaction_date >= :fromDate
                  AND sale.sales_transaction_date < :toDate
                  AND sale.status IN ('posted', 'reversed')
                  AND sale.return_amount > 0
                  AND (:channel = 'all' OR :channel = ($CHANNEL_SQL))
                  AND (CAST(:salesRepUserId AS uuid) IS NULL OR sale.owner_user_id = CAST(:salesRepUserId AS uuid))
            ), 0) AS return_amount,
            COALESCE((
                SELECT SUM(
                    (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                    * sale.gross_sale_amount
                )
                FROM sales_transaction_header sale
                WHERE sale.tenant_id = :tenantId
                  AND sale.sales_transaction_date >= :fromDate
                  AND sale.sales_transaction_date < :toDate
                  AND sale.status IN ('posted', 'reversed')
                  AND sale.sales_transaction_type = 'sample'
                  AND (:channel = 'all' OR :channel = ($CHANNEL_SQL))
                  AND (CAST(:salesRepUserId AS uuid) IS NULL OR sale.owner_user_id = CAST(:salesRepUserId AS uuid))
            ), 0) AS sample_amount
        """.trimIndent(),
        parameters(tenantId, salesRepUserId, from, to, fromDate, toDate, channel),
    ) { row, _ ->
        SalesPerformanceAggregateDto(
            salesAmount = row.getBigDecimal("sales_amount"),
            paymentAmount = row.getBigDecimal("payment_amount"),
            receivableBalance = row.getBigDecimal("receivable_balance"),
            salesRepProfit = row.getBigDecimal("sales_rep_profit"),
            returnAmount = row.getBigDecimal("return_amount"),
            sampleAmount = row.getBigDecimal("sample_amount"),
        )
    }

    fun channelBreakdown(
        tenantId: UUID,
        salesRepUserId: UUID?,
        from: Instant,
        to: Instant,
        fromDate: LocalDate,
        toDate: LocalDate,
        channel: String,
    ): List<SalesChannelAmountDto> = jdbc.query(
        """
        WITH channels(channel) AS (
            VALUES ('visit_sale'), ('courier_sale'), ('manual_sale'), ('other_sale')
        )
        SELECT channels.channel,
               COALESCE(SUM(
                   (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                   * sale.gross_sale_amount
               ), 0) AS sales_amount
        FROM channels
        LEFT JOIN sales_transaction_header sale
          ON sale.tenant_id = :tenantId
         AND sale.sales_transaction_type IN ('sale', 'sale_return')
         AND ($CHANNEL_SQL) = channels.channel
         AND sale.sales_transaction_date >= :fromDate
         AND sale.sales_transaction_date < :toDate
         AND sale.status IN ('posted', 'reversed')
         AND (CAST(:salesRepUserId AS uuid) IS NULL OR sale.owner_user_id = CAST(:salesRepUserId AS uuid))
        WHERE :channel = 'all' OR channels.channel = :channel
        GROUP BY channels.channel
        HAVING channels.channel IN ('visit_sale', 'courier_sale') OR SUM(
            (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
            * sale.gross_sale_amount
        ) <> 0
        ORDER BY channels.channel DESC
        """.trimIndent(),
        parameters(tenantId, salesRepUserId, from, to, fromDate, toDate, channel),
    ) { row, _ ->
        SalesChannelAmountDto(
            channel = row.getString("channel"),
            salesAmount = row.getBigDecimal("sales_amount"),
        )
    }

    private fun parameters(
        tenantId: UUID,
        salesRepUserId: UUID?,
        from: Instant,
        to: Instant,
        fromDate: LocalDate,
        toDate: LocalDate,
        channel: String,
    ) = MapSqlParameterSource()
        .addValue("tenantId", tenantId)
        .addValue("salesRepUserId", salesRepUserId)
        .addValue("fromInstant", Timestamp.from(from), Types.TIMESTAMP)
        .addValue("toInstant", Timestamp.from(to), Types.TIMESTAMP)
        .addValue("fromDate", fromDate)
        .addValue("toDate", toDate)
        .addValue("channel", channel)

    private companion object {
        const val CHANNEL_SQL = """CASE
            WHEN sale.sales_channel = 'visit' THEN 'visit_sale'
            WHEN sale.sales_channel IN ('courier', 'vehicle_courier') THEN 'courier_sale'
            WHEN sale.sales_channel = 'manual' THEN 'manual_sale'
            ELSE 'other_sale' END"""
    }
}
