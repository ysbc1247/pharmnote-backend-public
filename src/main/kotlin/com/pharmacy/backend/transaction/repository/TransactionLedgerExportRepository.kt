package com.pharmacy.backend.transaction.repository

import com.pharmacy.backend.transaction.dto.LedgerAccountSummary
import com.pharmacy.backend.transaction.dto.LedgerExportLabels
import com.pharmacy.backend.transaction.dto.LedgerExportLine
import com.pharmacy.backend.transaction.dto.TransactionLedgerLine
import com.pharmacy.backend.transaction.dto.TransactionLedgerSummary
import java.sql.ResultSet
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.PreparedStatementCallback
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

/** Supplemental exports reuse the exact current-owner scope and display filters of the ledger. */
@Repository
class TransactionLedgerExportRepository(private val jdbc: NamedParameterJdbcTemplate) {
    private val ledger = ClassPathResource("queries/transaction-ledger.sql").inputStream.bufferedReader().use { it.readText() }
    private val lines = """
        FROM visible v
        JOIN sales_transaction_detail d ON v.kind = 'sale' AND d.tenant_id = :tenant AND d.sales_transaction_id = v.id
        JOIN product_variant pv ON pv.tenant_id = d.tenant_id AND pv.product_variant_id = d.product_variant_id
        JOIN product pr ON pr.tenant_id = pv.tenant_id AND pr.product_id = pv.product_id
    """

    fun labels(p: MapSqlParameterSource): LedgerExportLabels = jdbc.queryForObject("""
        SELECT CASE WHEN CAST(:owner AS uuid) IS NULL THEN '전체담당자'
          ELSE COALESCE((SELECT name FROM application_user WHERE tenant_id = :tenant AND user_id = :owner), '담당자 확인 필요') END owner_name,
          CASE WHEN CAST(:account AS uuid) IS NULL THEN '전체 거래처'
          ELSE COALESCE((SELECT account_name FROM account WHERE tenant_id = :tenant AND account_id = :account), '거래처 확인 필요') END account_name
    """, p) { r, _ -> LedgerExportLabels(r.getString("owner_name"), r.getString("account_name")) }

    fun accountCount(p: MapSqlParameterSource): Long = jdbc.queryForObject(ledger + "SELECT COUNT(*) FROM accounts", p, Long::class.java)!!

    fun lineCount(p: MapSqlParameterSource): Long = jdbc.queryForObject(ledger + "SELECT COUNT(*) $lines", p, Long::class.java)!!

    fun streamAccounts(p: MapSqlParameterSource, consume: (LedgerAccountSummary) -> Unit) {
        stream(ledger + """
            SELECT a.account_name, a.account_code,
              COALESCE(SUM(r.delta) FILTER (WHERE r.business_date < :fromDate),0) opening,
              COALESCE(SUM(r.sale_amount) FILTER (WHERE r.business_date BETWEEN :fromDate AND :toDate),0) sales,
              COALESCE(SUM(r.return_amount) FILTER (WHERE r.business_date BETWEEN :fromDate AND :toDate),0) returns,
              COALESCE(SUM(r.payment_amount) FILTER (WHERE r.business_date BETWEEN :fromDate AND :toDate),0) payments,
              COALESCE(SUM(r.adjustment_amount) FILTER (WHERE r.business_date BETWEEN :fromDate AND :toDate),0) adjustments,
              COALESCE(SUM(r.delta) FILTER (WHERE r.business_date <= :toDate),0) closing,
              COALESCE(SUM(r.delta),0) current
            FROM accounts a LEFT JOIN amounts r ON r.account_id = a.account_id
            GROUP BY a.account_id, a.account_name, a.account_code ORDER BY a.account_name, a.account_id
        """, p) { r -> consume(LedgerAccountSummary(r.getString("account_name"), r.getString("account_code"),
            TransactionLedgerSummary(r.getBigDecimal("opening"), r.getBigDecimal("sales"), r.getBigDecimal("returns"),
                r.getBigDecimal("payments"), r.getBigDecimal("adjustments"), r.getBigDecimal("closing"), r.getBigDecimal("current")))) }
    }

    fun streamLines(p: MapSqlParameterSource, consume: (LedgerExportLine) -> Unit) {
        stream(ledger + """
            SELECT v.number, v.business_date, v.occurred_at, v.account_name, v.account_code, pr.product_name,
              concat_ws(' · ', pv.variant_name, pv.specification_text) variant_name, d.line_action,
              CASE WHEN d.line_action = 'sample' THEN 0 ELSE d.quantity END quantity,
              CASE WHEN d.line_action = 'sample' THEN d.quantity ELSE 0 END bonus,
              d.actual_account_sale_price unit_price, d.signed_line_amount amount
            $lines
            ORDER BY v.business_date, v.occurred_at, v.kind, v.id, d.sales_transaction_detail_id
        """, p) { r -> consume(LedgerExportLine(r.getString("number"), r.getDate("business_date").toLocalDate(), r.getTimestamp("occurred_at").toInstant(),
            r.getString("account_name"), r.getString("account_code"), TransactionLedgerLine(r.getString("product_name"),
                r.getString("variant_name"), r.getString("line_action"), r.getInt("quantity"),
                r.getBigDecimal("unit_price"), r.getBigDecimal("amount"), r.getInt("bonus")))) }
    }

    private fun stream(sql: String, p: MapSqlParameterSource, consume: (ResultSet) -> Unit) {
        jdbc.execute(sql, p, PreparedStatementCallback<Unit> { statement ->
            statement.fetchSize = 250
            statement.executeQuery().use { rs -> while (rs.next()) consume(rs) }
        })
    }
}
