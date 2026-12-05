package com.pharmacy.backend.transaction.repository

import com.pharmacy.backend.transaction.dto.*
import java.math.BigDecimal
import java.sql.ResultSet
import java.util.UUID
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class TransactionLedgerRepository(private val jdbc: NamedParameterJdbcTemplate) {
    private val ledger = ClassPathResource("queries/transaction-ledger.sql").inputStream.bufferedReader().use { it.readText() }
    private val purchases = ClassPathResource("queries/transaction-purchases.sql").inputStream.bufferedReader().use { it.readText() }

    fun totals(p: MapSqlParameterSource, purchase: Boolean): TransactionLedgerTotals = if (purchase) {
        jdbc.queryForObject(purchases + """
            SELECT COUNT(*) count,
              COALESCE(SUM(CASE WHEN reversal_of_purchase_transaction_id IS NULL THEN gross_purchase_amount ELSE -gross_purchase_amount END),0) purchase,
              COALESCE(SUM(CASE WHEN reversal_of_purchase_transaction_id IS NULL THEN return_amount ELSE -return_amount END),0) returns,
              COALESCE(SUM(CASE WHEN reversal_of_purchase_transaction_id IS NULL THEN total_purchase_amount ELSE -total_purchase_amount END),0) net
            FROM visible
        """, p) { r, _ -> TransactionLedgerTotals(r.getLong("count"), ZERO, ZERO, ZERO, ZERO,
            r.getBigDecimal("purchase"), r.getBigDecimal("returns"), r.getBigDecimal("net")) }!!
    } else {
        jdbc.queryForObject(ledger + "SELECT COUNT(*) count, $SUMS FROM visible", p) { r, _ ->
            TransactionLedgerTotals(r.getLong("count"), r.getBigDecimal("sale_amount"), r.getBigDecimal("return_amount"),
                r.getBigDecimal("payment_amount"), r.getBigDecimal("adjustment_amount"))
        }!!
    }

    fun summary(p: MapSqlParameterSource): TransactionLedgerSummary = jdbc.queryForObject(ledger + """
        SELECT COALESCE(SUM(delta) FILTER (WHERE business_date < :fromDate),0) opening,
          COALESCE(SUM(sale_amount) FILTER (WHERE business_date BETWEEN :fromDate AND :toDate),0) sales,
          COALESCE(SUM(return_amount) FILTER (WHERE business_date BETWEEN :fromDate AND :toDate),0) returns,
          COALESCE(SUM(payment_amount) FILTER (WHERE business_date BETWEEN :fromDate AND :toDate),0) payments,
          COALESCE(SUM(adjustment_amount) FILTER (WHERE business_date BETWEEN :fromDate AND :toDate),0) adjustments,
          COALESCE(SUM(delta) FILTER (WHERE business_date <= :toDate),0) closing,
          COALESCE(SUM(delta),0) current FROM amounts
    """, p) { r, _ -> TransactionLedgerSummary(r.getBigDecimal("opening"), r.getBigDecimal("sales"),
        r.getBigDecimal("returns"), r.getBigDecimal("payments"), r.getBigDecimal("adjustments"),
        r.getBigDecimal("closing"), r.getBigDecimal("current")) }!!

    fun rows(p: MapSqlParameterSource, purchase: Boolean): List<TransactionLedgerRow> = jdbc.query(
        (if (purchase) purchases else ledger) + "SELECT * FROM visible " + order(purchase) + " LIMIT :limit OFFSET :offset", p,
    ) { r, _ -> row(r, purchase) }

    /** JDBC cursor consumption must run inside the calling read-only transaction. No all-row list. */
    fun stream(p: MapSqlParameterSource, purchase: Boolean, ascending: Boolean = false, consume: (TransactionLedgerRow) -> Unit) {
        val ordering = if (!purchase && ascending) "ORDER BY business_date, occurred_at, kind, id" else order(purchase)
        jdbc.execute((if (purchase) purchases else ledger) + "SELECT * FROM visible " + ordering, p,
            org.springframework.jdbc.core.PreparedStatementCallback<Unit> { statement ->
                statement.fetchSize = 250
                statement.executeQuery().use { rs -> while (rs.next()) consume(row(rs, purchase)) }
            })
    }

    fun detail(p: MapSqlParameterSource, kind: String, id: UUID): TransactionLedgerRow? {
        p.addValue("id", id).addValue("kind", kind)
        val purchase = kind == "purchase"
        val sql = if (purchase) purchases + "SELECT * FROM visible WHERE purchase_transaction_id = :id"
            else ledger + "SELECT * FROM visible WHERE id = :id AND kind = :kind"
        return jdbc.query(sql, p) { r, _ -> row(r, purchase) }.singleOrNull()
    }

    fun lines(p: MapSqlParameterSource, kind: String): List<TransactionLedgerLine> {
        if (kind !in setOf("sale", "purchase")) return emptyList()
        val purchase = kind == "purchase"
        val table = if (purchase) "purchase_transaction_detail" else "sales_transaction_detail"
        val parent = if (purchase) "purchase_transaction_id" else "sales_transaction_id"
        val quantity = if (purchase) "d.chargeable_base_quantity" else "d.quantity"
        val price = if (purchase) "d.purchase_base_unit_price_snapshot" else "d.actual_account_sale_price"
        val amount = if (purchase) "d.signed_purchase_amount" else "d.signed_line_amount"
        val bonus = if (purchase) "d.bonus_base_quantity" else "0"
        return jdbc.query("""
            SELECT pr.product_name, concat_ws(' · ', v.variant_name, v.specification_text) variant_name,
              d.line_action, $quantity quantity, $price unit_price, $amount amount, $bonus bonus
            FROM $table d JOIN product_variant v ON v.tenant_id = d.tenant_id AND v.product_variant_id = d.product_variant_id
            JOIN product pr ON pr.tenant_id = v.tenant_id AND pr.product_id = v.product_id
            WHERE d.tenant_id = :tenant AND d.$parent = :id ORDER BY d.${table}_id
        """, p) { r, _ -> TransactionLedgerLine(r.getString("product_name"), r.getString("variant_name"),
            r.getString("line_action"), r.getInt("quantity"), r.getBigDecimal("unit_price"), r.getBigDecimal("amount"), r.getInt("bonus")) }
    }

    fun links(p: MapSqlParameterSource, row: TransactionLedgerRow): List<TransactionLedgerLink> {
        p.addValue("id", row.id).addValue("originalId", row.originalId).addValue("relatedId", row.relatedSaleId)
        val sql = if (row.kind == "purchase") purchases + """
            SELECT 'purchase' kind, purchase_transaction_id id, purchase_transaction_no number FROM visible
            WHERE purchase_transaction_id = :originalId OR reversal_of_purchase_transaction_id = :id
        """ else ledger + """
            SELECT kind, id, number FROM visible WHERE
              (kind = :kind AND (id = :originalId OR original_id = :id))
              OR (kind = 'sale' AND id = :relatedId)
              OR (:kind = 'sale' AND kind = 'payment' AND related_sale_id = :id)
        """
        val transactions = jdbc.query(sql, p) { r, _ -> TransactionLedgerLink(r.getString("kind"), r.uuid("id")!!, r.getString("number")) }
        // The parent has already passed the same current-owner scope as list/export. Only identifiers
        // and document numbers are exposed here; destination operations retain their own authority.
        val documents = when (row.kind) {
            "purchase" -> """
                SELECT 'purchase_request' kind, pr.purchase_request_header_id id, pr.request_no number
                FROM purchase_transaction_header p JOIN purchase_request_header pr
                  ON pr.tenant_id=p.tenant_id AND pr.purchase_request_header_id=p.purchase_request_header_id
                WHERE p.tenant_id=:tenant AND p.purchase_transaction_id=:id
                UNION ALL
                SELECT 'courier', cr.courier_request_id, cr.courier_request_no
                FROM purchase_transaction_header p JOIN courier_shipment_header cs
                  ON cs.tenant_id=p.tenant_id AND cs.courier_shipment_id=p.courier_shipment_id
                JOIN courier_request_header cr ON cr.tenant_id=cs.tenant_id AND cr.courier_request_id=cs.courier_request_id
                WHERE p.tenant_id=:tenant AND p.purchase_transaction_id=:id
            """
            "sale" -> """
                SELECT 'visit' kind, v.visit_session_id id, NULL::text number
                FROM sales_transaction_header s JOIN visit_session_header v
                  ON v.tenant_id=s.tenant_id AND v.visit_session_id=s.source_visit_session_id AND v.account_id=s.account_id
                WHERE s.tenant_id=:tenant AND s.sales_transaction_id=:id
                UNION ALL
                SELECT 'courier', cr.courier_request_id, cr.courier_request_no
                FROM sales_transaction_header s JOIN courier_shipment_header cs
                  ON cs.tenant_id=s.tenant_id AND cs.courier_shipment_id=s.source_courier_shipment_id
                JOIN courier_request_header cr ON cr.tenant_id=cs.tenant_id AND cr.courier_request_id=cs.courier_request_id AND cr.account_id=s.account_id
                WHERE s.tenant_id=:tenant AND s.sales_transaction_id=:id
            """
            else -> null
        }
        return transactions + (documents?.let { jdbc.query(it, p) { r, _ -> TransactionLedgerLink(r.getString("kind"), r.uuid("id")!!, r.getString("number")) } } ?: emptyList())
    }

    fun options(p: MapSqlParameterSource, purchase: Boolean): List<List<TransactionLedgerOption>> {
        // Owner choices describe responsibility across history, independently of the selected
        // date, document filters or owner. Preserve the representative's fixed identity.
        val ownerParams = MapSqlParameterSource(p.values).addValue("owner", null)
        val owners = if (purchase) jdbc.query(purchases + """
            SELECT DISTINCT u.user_id id, u.name, NULL::text code
            FROM application_user u
            WHERE u.tenant_id = :tenant AND (
              (NOT :isAdmin AND u.user_id = :actor)
              OR (:isAdmin AND EXISTS (
                SELECT 1 FROM scoped p WHERE
                  (p.purchase_channel = 'direct' AND p.purchaser_user_id = u.user_id)
                  OR (p.purchase_channel = 'car_receipt'
                    AND (p.purchaser_user_id = u.user_id OR p.location_owner_id = u.user_id))
                  OR (p.purchase_channel = 'courier_direct' AND p.current_owner_user_id = u.user_id)
              ))
            ) ORDER BY u.name, u.user_id
        """, ownerParams, ::option) else jdbc.query("""
            SELECT u.user_id id, u.name, NULL::text code FROM application_user u
            WHERE u.tenant_id = :tenant AND (
              (NOT :isAdmin AND u.user_id = :actor)
              OR (:isAdmin AND (
                (u.status = 'active' AND EXISTS (
                  SELECT 1 FROM application_user_role r WHERE r.tenant_id = u.tenant_id
                    AND r.user_id = u.user_id AND r.role_code = 'sales_rep'
                ))
                OR EXISTS (SELECT 1 FROM account a WHERE a.tenant_id = u.tenant_id
                  AND a.current_owner_user_id = u.user_id)
              ))
            ) ORDER BY u.name, u.user_id
        """, ownerParams, ::option)
        val accounts = jdbc.query(ledger + "SELECT account_id id, account_name name, account_code code FROM accounts ORDER BY account_name, account_id LIMIT 100", p, ::option)
        if (!purchase) return listOf(owners, accounts, emptyList(), emptyList())
        val suppliers = jdbc.query(purchases + "SELECT DISTINCT supplier_id id, supplier_name name, supplier_code code FROM scoped WHERE (:search = '' OR POSITION(LOWER(:search) IN LOWER(supplier_name || ' ' || supplier_code)) > 0) ORDER BY name, id LIMIT 100", p, ::option)
        val locations = jdbc.query(purchases + "SELECT DISTINCT destination_stock_location_id id, location_name name, NULL::text code FROM scoped WHERE destination_stock_location_id IS NOT NULL ORDER BY name, id LIMIT 100", p, ::option)
        return listOf(owners, accounts, suppliers, locations)
    }

    private fun option(r: ResultSet, unused: Int) = TransactionLedgerOption(r.uuid("id")!!, r.getString("name"), r.getString("code"))

    private fun row(r: ResultSet, purchase: Boolean): TransactionLedgerRow {
        if (purchase) {
            val sign = if (r.uuid("reversal_of_purchase_transaction_id") == null) BigDecimal.ONE else -BigDecimal.ONE
            return TransactionLedgerRow(r.uuid("purchase_transaction_id")!!, "purchase", r.getDate("purchase_date").toLocalDate(),
                (r.getTimestamp("posted_at") ?: r.getTimestamp("created_at")).toInstant(), r.getString("purchase_transaction_no"),
                r.uuid("account_id"), r.getString("account_name"), r.getString("account_code"), r.uuid("purchaser_user_id"),
                r.getString("owner_name"), r.getString("current_owner_name"), r.getString("purchase_channel"),
                r.getString("purchase_channel"), null, ZERO, ZERO, ZERO, ZERO, null, r.getString("status"), r.getString("memo"),
                r.uuid("reversal_of_purchase_transaction_id"), null, r.uuid("supplier_id"), r.getString("supplier_name"),
                r.getString("supplier_code"), r.uuid("destination_stock_location_id"), r.getString("location_name"), r.getString("request_number"),
                r.getBigDecimal("gross_purchase_amount") * sign, r.getBigDecimal("return_amount") * sign,
                r.getBigDecimal("total_purchase_amount") * sign)
        }
        return TransactionLedgerRow(r.uuid("id")!!, r.getString("kind"), r.getDate("business_date").toLocalDate(),
            r.getTimestamp("occurred_at").toInstant(), r.getString("number"), r.uuid("account_id"), r.getString("account_name"),
            r.getString("account_code"), r.uuid("owner_user_id"), r.getString("owner_name"), r.getString("current_owner_name"),
            r.getString("transaction_type"), r.getString("channel"), r.getString("payment_method"), r.getBigDecimal("sale_amount"),
            r.getBigDecimal("return_amount"), r.getBigDecimal("payment_amount"), r.getBigDecimal("adjustment_amount"),
            r.getBigDecimal("balance_after"), r.getString("status"), r.getString("memo"), r.uuid("original_id"), r.uuid("related_sale_id"),
            canReverse = r.getBoolean("can_reverse"))
    }

    private fun ResultSet.uuid(column: String) = getObject(column, UUID::class.java)
    private fun order(purchase: Boolean) = if (purchase) "ORDER BY purchase_date DESC, COALESCE(posted_at, created_at) DESC, purchase_transaction_id DESC"
        else "ORDER BY business_date DESC, occurred_at DESC, kind DESC, id DESC"
    private companion object {
        val ZERO = BigDecimal.ZERO
        const val SUMS = "COALESCE(SUM(sale_amount),0) sale_amount, COALESCE(SUM(return_amount),0) return_amount, COALESCE(SUM(payment_amount),0) payment_amount, COALESCE(SUM(adjustment_amount),0) adjustment_amount"
    }
}
