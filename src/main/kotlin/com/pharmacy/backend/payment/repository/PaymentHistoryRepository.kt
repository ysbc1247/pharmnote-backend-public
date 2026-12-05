package com.pharmacy.backend.payment.repository

import com.pharmacy.backend.payment.dto.PaymentHistoryItemDto
import java.math.BigDecimal
import java.sql.Timestamp
import java.sql.Types
import java.time.Instant
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class PaymentHistoryRepository(private val jdbc: NamedParameterJdbcTemplate) {
    fun read(
        tenantId: UUID, collectorId: UUID?, from: Instant, to: Instant, channel: String,
        accountId: UUID?, search: String, sourceType: String, beforeTime: Instant?, beforeId: UUID?, limit: Int,
    ): Triple<List<PaymentHistoryItemDto>, BigDecimal, Long> {
        val parameters = MapSqlParameterSource()
            .addValue("tenantId", tenantId).addValue("salesRepUserId", collectorId)
            .addValue("fromInstant", Timestamp.from(from), Types.TIMESTAMP)
            .addValue("toInstant", Timestamp.from(to), Types.TIMESTAMP)
            .addValue("channel", channel).addValue("accountId", accountId)
            .addValue("search", search).addValue("sourceType", sourceType)
            .addValue("beforeTime", beforeTime?.let(Timestamp::from), Types.TIMESTAMP)
            .addValue("beforeId", beforeId).addValue("limit", limit + 1)
        val scope = """
            FROM payment payment
            JOIN account account ON account.tenant_id = payment.tenant_id AND account.account_id = payment.account_id
            LEFT JOIN sales_transaction_header sale ON sale.tenant_id = payment.tenant_id
                AND sale.sales_transaction_id = payment.sales_transaction_id
            WHERE ${PaymentReportScope.PREDICATE}
              AND (CAST(:accountId AS uuid) IS NULL OR payment.account_id = CAST(:accountId AS uuid))
              AND (:search = '' OR POSITION(LOWER(:search) IN LOWER(account.account_name)) > 0)
              AND (:sourceType = 'all' OR :sourceType = ($SOURCE_TYPE))
        """.trimIndent()
        val totals = jdbc.queryForObject("SELECT COALESCE(SUM($SIGNED_AMOUNT), 0) amount, COUNT(*) count $scope", parameters) { row, _ ->
            row.getBigDecimal("amount") to row.getLong("count")
        }
        val items = jdbc.query("""
            SELECT payment.*, account.account_name, sale.sales_channel, ($SOURCE_TYPE) source_type,
                ($SIGNED_AMOUNT) signed_amount,
                (SELECT ledger.balance_after FROM receivable_ledger ledger
                 WHERE ledger.tenant_id = payment.tenant_id AND ledger.account_id = payment.account_id
                   AND ((ledger.source_type = 'payment' AND ledger.source_id = payment.payment_id)
                    OR (ledger.source_type = 'sales_transaction' AND ledger.source_id = payment.sales_transaction_id
                        AND payment.idempotency_key IS NOT NULL
                        AND ledger.idempotency_key = payment.idempotency_key || ':receivable'))
                 ORDER BY ledger.ledger_sequence_no DESC LIMIT 1) balance_after
            $scope
              AND (CAST(:beforeTime AS timestamp) IS NULL OR (payment.paid_at, payment.payment_id)
                < (CAST(:beforeTime AS timestamp), CAST(:beforeId AS uuid)))
            ORDER BY payment.paid_at DESC, payment.payment_id DESC LIMIT :limit
        """.trimIndent(), parameters) { row, _ ->
            PaymentHistoryItemDto(
                paymentId = row.getObject("payment_id", UUID::class.java),
                accountId = row.getObject("account_id", UUID::class.java),
                accountName = row.getString("account_name"), paidAt = row.getTimestamp("paid_at").toInstant(),
                paymentMethod = row.getString("payment_method"), amount = row.getBigDecimal("payment_amount"),
                signedAmount = row.getBigDecimal("signed_amount"), status = row.getString("status"),
                originalPaymentId = row.getObject("reversal_of_payment_id", UUID::class.java),
                salesTransactionId = row.getObject("sales_transaction_id", UUID::class.java),
                sourceChannel = row.getString("sales_channel"), sourceType = row.getString("source_type"),
                reference = row.getString("payment_reference_no"), balanceAfter = row.getBigDecimal("balance_after"),
            )
        }
        return Triple(items, totals.first, totals.second)
    }

    private companion object {
        const val SIGNED_AMOUNT = "CASE WHEN payment.reversal_of_payment_id IS NULL THEN payment.payment_amount ELSE -payment.payment_amount END"
        const val SOURCE_TYPE = """CASE WHEN sale.sales_transaction_id IS NULL THEN 'standalone'
            WHEN sale.sales_channel = 'visit' THEN 'visit_sale'
            WHEN sale.sales_channel IN ('courier', 'vehicle_courier') THEN 'courier_sale'
            ELSE 'other_sale' END"""
    }
}
