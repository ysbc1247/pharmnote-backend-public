package com.pharmacy.backend.sales.repository

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@Repository
class ManualSalesPriceRepository(private val jdbc: NamedParameterJdbcTemplate) {
    fun recent(tenantId: UUID, accountId: UUID, productIds: Collection<UUID>, date: LocalDate): Map<UUID, ManualPriceCandidate> {
        if (productIds.isEmpty()) return emptyMap()
        return jdbc.query("""
            SELECT DISTINCT ON (v.product_id) v.product_id, d.sales_transaction_detail_id,
                d.actual_account_sale_price, h.sales_transaction_date
            FROM sales_transaction_detail d JOIN sales_transaction_header h
              ON h.tenant_id=d.tenant_id AND h.sales_transaction_id=d.sales_transaction_id
            JOIN product_variant v ON v.tenant_id=d.tenant_id AND v.product_variant_id=d.product_variant_id
            WHERE h.tenant_id=:tenant AND h.account_id=:account AND v.product_id IN (:products)
              AND h.status='posted' AND h.reversal_of_sales_transaction_id IS NULL
              AND d.line_action='sale' AND h.sales_transaction_date<=:date
            ORDER BY v.product_id, h.sales_transaction_date DESC, h.posted_at DESC, d.sales_transaction_detail_id DESC
        """, mapOf("tenant" to tenantId, "account" to accountId, "products" to productIds, "date" to date)) { row, _ ->
            row.getObject("product_id", UUID::class.java) to ManualPriceCandidate(
                "recent_actual_sale", row.getObject("sales_transaction_detail_id", UUID::class.java),
                row.getBigDecimal("actual_account_sale_price"), row.getObject("sales_transaction_date", LocalDate::class.java), 3)
        }.toMap()
    }
}

data class ManualPriceCandidate(val type: String, val id: UUID, val price: BigDecimal, val date: LocalDate, val priority: Int)
