package com.pharmacy.backend.visit.repository

import com.pharmacy.backend.visit.dto.*
import java.math.BigDecimal
import java.sql.ResultSet
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

/** Reads only the already-authorized page. Every join retains Tenant and exact source identity. */
@Repository
class VisitHistoryFinancialRepository(private val jdbc: NamedParameterJdbcTemplate) {
    fun states(tenantId: UUID, visitIds: List<UUID>): Map<UUID, VisitHistoryFinancialStateDto> {
        if (visitIds.isEmpty()) return emptyMap()
        require(visitIds.size <= 100)
        val p = MapSqlParameterSource("tenant", tenantId).addValue("visits", visitIds)
        val headers = jdbc.query("""
            SELECT s.* FROM sales_transaction_header s
            WHERE s.tenant_id=:tenant AND s.source_visit_session_id IN (:visits)
              AND s.status IN ('posted','reversed') ORDER BY s.created_at,s.sales_transaction_id
        """, p) { s, _ -> s.uuid("source_visit_session_id")!! to VisitHistoryTransactionDto(
            s.uuid("sales_transaction_id")!!, s.getString("sales_transaction_no"),s.uuid("reversal_of_sales_transaction_id"),
            s.getString("status"),s.getString("sales_transaction_type"),s.getBigDecimal("gross_sale_amount"),
            s.getBigDecimal("return_amount"),s.getBigDecimal("net_sales_amount"),s.getTimestamp("posted_at")?.toInstant(),
            s.getString("memo"),emptyList(),"unavailable",emptyList()) }
        val lines = jdbc.query("""
            SELECT d.*,pr.product_name,v.variant_name FROM sales_transaction_detail d
            JOIN sales_transaction_header s ON s.tenant_id=d.tenant_id AND s.sales_transaction_id=d.sales_transaction_id
            JOIN product_variant v ON v.tenant_id=d.tenant_id AND v.product_variant_id=d.product_variant_id
            JOIN product pr ON pr.tenant_id=v.tenant_id AND pr.product_id=v.product_id
            WHERE s.tenant_id=:tenant AND s.source_visit_session_id IN (:visits)
            ORDER BY d.sales_transaction_detail_id
        """,p) { d,_ -> d.uuid("sales_transaction_id")!! to VisitHistoryTransactionLineDto(
            d.uuid("sales_transaction_detail_id")!!,d.uuid("source_visit_session_detail_id"),d.uuid("product_variant_id")!!,
            d.getString("product_name"),d.getString("variant_name"),d.getString("line_action"),d.getInt("quantity"),null) }.groupBy({it.first},{it.second})
        val movements = jdbc.query("""
            SELECT m.*,l.location_name FROM inventory_movement m
            JOIN sales_transaction_header s ON s.tenant_id=m.tenant_id AND s.sales_transaction_id=m.source_id
            LEFT JOIN stock_location l ON l.tenant_id=m.tenant_id AND l.stock_location_id=m.stock_location_id
            WHERE s.tenant_id=:tenant AND s.source_visit_session_id IN (:visits) AND m.source_type='sales_transaction'
            ORDER BY m.occurred_at,m.inventory_movement_id
        """,p) { m,_ -> m.uuid("source_id")!! to VisitHistoryMovementDto(m.uuid("inventory_movement_id")!!,
            m.uuid("source_id")!!,m.uuid("source_line_id"),m.uuid("reversal_of_inventory_movement_id"),
            m.uuid("product_variant_id")!!,m.uuid("stock_location_id")!!,m.getString("location_name"),
            m.getInt("quantity_delta"),m.getTimestamp("occurred_at").toInstant()) }.groupBy({it.first},{it.second})
        val payments = jdbc.query("""
            SELECT p.*,s.source_visit_session_id FROM payment p JOIN sales_transaction_header s
              ON s.tenant_id=p.tenant_id AND s.sales_transaction_id=p.sales_transaction_id
            WHERE s.tenant_id=:tenant AND s.source_visit_session_id IN (:visits)
            ORDER BY p.paid_at,p.payment_id
        """,p) { a,_ -> a.uuid("source_visit_session_id")!! to VisitHistoryPaymentDto(a.uuid("payment_id")!!,
            a.uuid("reversal_of_payment_id"),a.uuid("sales_transaction_id")!!,a.getString("status"),
            a.getBigDecimal("payment_amount"),a.getTimestamp("paid_at").toInstant(),a.getString("payment_reference_no")) }.groupBy({it.first},{it.second})
        return headers.groupBy({it.first},{it.second}).mapValues { (visit, rows) ->
            val originals=rows.filter { it.originalTransactionId==null }
            val reversals=rows.filter { it.originalTransactionId!=null && it.status=="posted" }
            val financial=originals.filter { it.transactionType!="sample" }
            val cancelled=financial.count { original -> reversals.any { it.originalTransactionId==original.id } }
            val salesKnown=financial.all { it.status=="posted" || reversals.any { reversal -> reversal.originalTransactionId==it.id } }
            val ps=payments[visit].orEmpty()
            val originalPayments=ps.filter { it.originalPaymentId==null }
            val paymentReversals=ps.filter { it.originalPaymentId!=null && it.status=="posted" }
            val reversedPayments=originalPayments.count { original -> paymentReversals.any { it.originalPaymentId==original.id } }
            val completeRows=rows.map { t ->
                val linkedReversal=reversals.any { it.originalTransactionId==t.id }
                val ls=lines[t.id].orEmpty().map { it.copy(effectiveQuantity=when {
                    t.originalTransactionId!=null -> null
                    linkedReversal -> 0
                    t.status=="posted" -> it.quantity
                    else -> null
                }) }
                val ms=movements[t.id].orEmpty()
                t.copy(lines=ls,movements=ms,inventoryEvidence=if(ls.isNotEmpty() && ls.all { line ->
                    ms.filter { it.transactionLineId==line.id && it.productVariantId==line.productVariantId }
                        .sumOf { it.quantityDelta } == (if(t.originalTransactionId==null) -1 else 1) *
                        (if(line.lineType=="return") -1 else 1)*line.quantity
                }) "recorded" else "unavailable")
            }
            VisitHistoryFinancialStateDto(status(financial.size,cancelled,salesKnown),
                status(originalPayments.size,reversedPayments,originalPayments.all { it.status=="posted" || paymentReversals.any { rev -> rev.originalPaymentId==it.id } }),
                if(salesKnown) financial.fold(BigDecimal.ZERO) { sum,t -> sum+t.netSalesAmount }-
                    reversals.filter { rev -> financial.any { it.id==rev.originalTransactionId } }.fold(BigDecimal.ZERO) { sum,t -> sum+t.netSalesAmount } else null,
                if(salesKnown) -reversals.filter { rev -> financial.any { it.id==rev.originalTransactionId } }.fold(BigDecimal.ZERO) { sum,t -> sum+t.netSalesAmount } else null,
                originalPayments.fold(BigDecimal.ZERO) { sum,t -> sum+t.amount },
                if(originalPayments.all { it.status=="posted" || paymentReversals.any { rev -> rev.originalPaymentId==it.id } })
                    originalPayments.fold(BigDecimal.ZERO) { sum,t -> sum+t.amount }-paymentReversals.fold(BigDecimal.ZERO) { sum,t -> sum+t.amount } else null,
                completeRows,ps)
        }
    }
    private fun status(total:Int,reversed:Int,known:Boolean)=when { !known -> "unknown"; total==0 -> "none"; reversed==total -> "reversed"; reversed>0 -> "partial"; else -> "active" }
    private fun ResultSet.uuid(column:String)=getObject(column,UUID::class.java)
}
