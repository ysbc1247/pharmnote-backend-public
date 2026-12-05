package com.pharmacy.backend.inventory.repository

import com.pharmacy.backend.inventory.dto.*
import java.sql.ResultSet
import java.util.UUID
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class InventoryPriceRepository(private val jdbc: NamedParameterJdbcTemplate) {
    private val summarySql = ClassPathResource("queries/inventory-price-summary.sql").inputStream.bufferedReader().use { it.readText() }
    private val historySql = ClassPathResource("queries/inventory-price-history.sql").inputStream.bufferedReader().use { it.readText() }

    fun summaries(p: MapSqlParameterSource): List<InventoryPriceSummary> = jdbc.query(summarySql, p) { r, _ ->
        val multiple = r.getInt("supplier_count") > 1
        InventoryPriceSummary(r.uuid("product_variant_id")!!, r.uuid("product_id")!!, r.getString("product_name"),
            r.getString("variant_name"), r.getString("base_unit_code"),
            if (multiple) "multiple_suppliers" else if (r.getBigDecimal("purchase_price") == null) "unregistered" else "registered",
            if (multiple) null else r.getString("supplier_name"), r.getBigDecimal("purchase_price"),
            r.getBigDecimal("dispatch_unit_price"), r.getBigDecimal("default_account_sale_price"), r.getBigDecimal("recommended_retail_price"))
    }

    fun count(p: MapSqlParameterSource): Long = jdbc.queryForObject(historySql + " SELECT count(*) FROM visible", p, Long::class.java) ?: 0

    fun history(p: MapSqlParameterSource, unit: String): List<InventoryPriceHistoryRow> = jdbc.query(historySql + """
        SELECT * FROM visible ORDER BY business_date DESC, occurred_at DESC, transaction_type DESC, id DESC LIMIT :limit OFFSET :offset
    """, p) { r, _ ->
        InventoryPriceHistoryRow(r.uuid("id")!!, r.uuid("transaction_id")!!, r.getString("transaction_number"),
            r.getDate("business_date").toLocalDate(), r.getTimestamp("occurred_at").toInstant(), r.getString("transaction_type"),
            r.getString("party_name"), r.getString("party_code"), r.getString("actor_name"), r.getString("line_action"),
            r.getInt("quantity"), r.getInt("bonus_quantity"), r.getInt("received_quantity"), unit,
            r.nullableInt("entered_quantity"), r.getString("pack_unit_code"),
            r.nullableInt("base_units_per_pack"), r.getBigDecimal("unit_price"), r.getBigDecimal("amount"),
            r.getString("status"), r.uuid("original_id"), r.getString("original_number"))
    }

    private fun ResultSet.uuid(column: String): UUID? = getObject(column, UUID::class.java)
    private fun ResultSet.nullableInt(column: String): Int? = getInt(column).takeUnless { wasNull() }
}
