package com.pharmacy.backend.account.repository

import com.pharmacy.backend.account.dto.AccountFinancialSummarySort
import java.sql.ResultSet
import java.sql.Timestamp
import java.sql.Types
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class AccountFinancialSummaryRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) {
    fun find(
        tenantId: UUID,
        ownerUserId: UUID?,
        fromDate: LocalDate,
        toDate: LocalDate,
        fromInstant: Instant,
        toInstant: Instant,
        keyword: String?,
        sido: String?,
        sigungu: String?,
        sort: AccountFinancialSummarySort,
        offset: Int,
        limit: Int,
    ): AccountFinancialSummaryRepositoryResult {
        val records = jdbc.query(
            """
            WITH filtered_accounts AS (
                SELECT account.account_id,
                       account.account_name,
                       account.current_receivable_amount_cache
                FROM account account
                WHERE account.tenant_id = :tenantId
                  AND (CAST(:ownerUserId AS uuid) IS NULL
                       OR account.current_owner_user_id = CAST(:ownerUserId AS uuid))
                  AND (CAST(:keyword AS text) IS NULL
                       OR account.account_name ILIKE CAST(:keywordPattern AS text))
                  AND (CAST(:sido AS text) IS NULL OR split_part(
                      regexp_replace(trim(COALESCE(account.address1, '')), '\s+', ' ', 'g'),
                      ' ', 1
                  ) = :sido)
                  AND (CAST(:sigungu AS text) IS NULL OR split_part(
                      regexp_replace(trim(COALESCE(account.address1, '')), '\s+', ' ', 'g'),
                      ' ', 2
                  ) = :sigungu)
            ), period_sales AS (
                SELECT sale.account_id,
                       SUM(
                           (CASE WHEN sale.reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                           * sale.net_sales_amount
                       ) AS net_sales_amount
                FROM sales_transaction_header sale
                JOIN filtered_accounts account ON account.account_id = sale.account_id
                WHERE sale.tenant_id = :tenantId
                  AND sale.sales_transaction_date >= :fromDate
                  AND sale.sales_transaction_date <= :toDate
                  AND sale.status IN ('posted', 'reversed')
                  AND sale.sales_transaction_type IN ('sale', 'sale_return', 'return')
                GROUP BY sale.account_id
            ), period_collections AS (
                SELECT payment.account_id,
                       SUM(
                           (CASE WHEN payment.reversal_of_payment_id IS NULL THEN 1 ELSE -1 END)
                           * payment.payment_amount
                       ) AS collection_amount
                FROM payment payment
                JOIN filtered_accounts account ON account.account_id = payment.account_id
                WHERE payment.tenant_id = :tenantId
                  AND payment.paid_at >= :fromInstant
                  AND payment.paid_at < :toInstant
                  AND payment.status IN ('posted', 'reversed')
                GROUP BY payment.account_id
            ), initial_receivables AS (
                SELECT DISTINCT ON (ledger.account_id)
                       ledger.account_id,
                       ledger.amount_delta AS initial_receivable_amount
                FROM receivable_ledger ledger
                JOIN filtered_accounts account ON account.account_id = ledger.account_id
                WHERE ledger.tenant_id = :tenantId
                  AND ledger.entry_type = 'migration_balance'
                  AND ledger.source_type = 'migration'
                  AND NOT EXISTS (
                      SELECT 1
                      FROM receivable_ledger reversal
                      WHERE reversal.tenant_id = ledger.tenant_id
                        AND reversal.reversal_of_receivable_id = ledger.receivable_id
                  )
                ORDER BY ledger.account_id, ledger.ledger_sequence_no, ledger.receivable_id
            ), summaries AS (
                SELECT account.account_id,
                       account.account_name,
                       COALESCE(sales.net_sales_amount, 0) AS net_sales_amount,
                       COALESCE(collections.collection_amount, 0) AS collection_amount,
                       initial.initial_receivable_amount,
                       initial.account_id IS NOT NULL AS initial_receivable_registered,
                       account.current_receivable_amount_cache AS current_receivable_amount
                FROM filtered_accounts account
                LEFT JOIN period_sales sales ON sales.account_id = account.account_id
                LEFT JOIN period_collections collections ON collections.account_id = account.account_id
                LEFT JOIN initial_receivables initial ON initial.account_id = account.account_id
            ), totals AS (
                SELECT COUNT(*) AS total_count,
                       COALESCE(SUM(net_sales_amount), 0) AS total_net_sales_amount,
                       COALESCE(SUM(collection_amount), 0) AS total_collection_amount,
                       COALESCE(SUM(current_receivable_amount), 0) AS total_current_receivable_amount
                FROM summaries
            )
            SELECT page.account_id,
                   page.account_name,
                   page.net_sales_amount,
                   page.collection_amount,
                   page.initial_receivable_amount,
                   page.initial_receivable_registered,
                   page.current_receivable_amount,
                   totals.total_count,
                   totals.total_net_sales_amount,
                   totals.total_collection_amount,
                   totals.total_current_receivable_amount
            FROM totals
            LEFT JOIN LATERAL (
                SELECT *
                FROM summaries
                ORDER BY ${orderBy(sort)}
                LIMIT :fetchLimit OFFSET :offset
            ) page ON TRUE
            """.trimIndent(),
            parameters(
                tenantId = tenantId,
                ownerUserId = ownerUserId,
                fromDate = fromDate,
                fromInstant = fromInstant,
                toInstant = toInstant,
                keyword = keyword,
                sido = sido,
                sigungu = sigungu,
                offset = offset,
                limit = limit,
                toDate = toDate,
            ),
        ) { row, _ -> record(row) }

        val first = records.singleOrNull { it.row == null } ?: records.first()
        return AccountFinancialSummaryRepositoryResult(
            rows = records.mapNotNull(Record::row),
            totalCount = first.totalCount,
            totalNetSalesAmount = first.totalNetSalesAmount,
            totalCollectionAmount = first.totalCollectionAmount,
            totalCurrentReceivableAmount = first.totalCurrentReceivableAmount,
        )
    }

    private fun parameters(
        tenantId: UUID,
        ownerUserId: UUID?,
        fromDate: LocalDate,
        toDate: LocalDate,
        fromInstant: Instant,
        toInstant: Instant,
        keyword: String?,
        sido: String?,
        sigungu: String?,
        offset: Int,
        limit: Int,
    ) = MapSqlParameterSource()
        .addValue("tenantId", tenantId)
        .addValue("ownerUserId", ownerUserId)
        .addValue("fromDate", fromDate)
        .addValue("toDate", toDate)
        .addValue("fromInstant", Timestamp.from(fromInstant), Types.TIMESTAMP)
        .addValue("toInstant", Timestamp.from(toInstant), Types.TIMESTAMP)
        .addValue("keyword", keyword, Types.VARCHAR)
        .addValue("keywordPattern", keyword?.let { "%$it%" }, Types.VARCHAR)
        .addValue("sido", sido, Types.VARCHAR)
        .addValue("sigungu", sigungu, Types.VARCHAR)
        .addValue("offset", offset)
        .addValue("fetchLimit", limit + 1)

    private fun orderBy(sort: AccountFinancialSummarySort): String = when (sort) {
        AccountFinancialSummarySort.ACCOUNT_NAME_ASC ->
            "account_name ASC, account_id ASC"
        AccountFinancialSummarySort.NET_SALES_DESC ->
            "net_sales_amount DESC, account_name ASC, account_id ASC"
        AccountFinancialSummarySort.COLLECTION_DESC ->
            "collection_amount DESC, account_name ASC, account_id ASC"
        AccountFinancialSummarySort.CURRENT_RECEIVABLE_DESC ->
            "current_receivable_amount DESC, account_name ASC, account_id ASC"
        AccountFinancialSummarySort.INITIAL_RECEIVABLE_UNREGISTERED ->
            "initial_receivable_registered ASC, account_name ASC, account_id ASC"
    }

    private fun record(row: ResultSet): Record = Record(
        row = row.getObject("account_id", UUID::class.java)?.let { accountId ->
            AccountFinancialSummaryRepositoryRow(
                accountId = accountId,
                accountName = row.getString("account_name"),
                netSalesAmount = row.getBigDecimal("net_sales_amount"),
                collectionAmount = row.getBigDecimal("collection_amount"),
                initialReceivableAmount = row.getBigDecimal("initial_receivable_amount"),
                initialReceivableRegistered = row.getBoolean("initial_receivable_registered"),
                currentReceivableAmount = row.getBigDecimal("current_receivable_amount"),
            )
        },
        totalCount = row.getLong("total_count"),
        totalNetSalesAmount = row.getBigDecimal("total_net_sales_amount"),
        totalCollectionAmount = row.getBigDecimal("total_collection_amount"),
        totalCurrentReceivableAmount = row.getBigDecimal("total_current_receivable_amount"),
    )

    private data class Record(
        val row: AccountFinancialSummaryRepositoryRow?,
        val totalCount: Long,
        val totalNetSalesAmount: java.math.BigDecimal,
        val totalCollectionAmount: java.math.BigDecimal,
        val totalCurrentReceivableAmount: java.math.BigDecimal,
    )
}
