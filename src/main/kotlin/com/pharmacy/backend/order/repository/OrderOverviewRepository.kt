package com.pharmacy.backend.order.repository

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.order.dto.OrderOverviewDto
import com.pharmacy.backend.order.dto.OrderOverviewLineDto
import com.pharmacy.backend.order.dto.OrderOverviewQueryDto
import java.sql.Timestamp
import java.time.ZoneId
import java.util.UUID
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class OrderOverviewRepository(private val jdbc: NamedParameterJdbcTemplate) {
    fun overview(actor: ActorDto, query: OrderOverviewQueryDto): OrderOverviewDto {
        val zone = ZoneId.of("Asia/Seoul")
        val from = query.from?.atStartOfDay(zone)?.toInstant()
        val to = query.to?.plusDays(1)?.atStartOfDay(zone)?.toInstant()
        val params = mapOf("tenant" to actor.tenantId, "user" to actor.userId,
            "admin" to actor.roles.contains(AuthorizationService.ADMIN_ROLE), "account" to query.accountId,
            "from" to from?.let(Timestamp::from), "to" to to?.let(Timestamp::from),
            "status" to query.status, "previous" to query.includePrevious,
            "search" to query.search?.trim().orEmpty(), "size" to query.size, "offset" to query.page.toLong() * query.size)
        val previous = jdbc.queryForObject(BASE + "SELECT count(*) FROM visible WHERE CAST(:from AS timestamptz) IS NOT NULL AND created_at<:from AND status IN ('open','partially_fulfilled')", params, Long::class.java) ?: 0
        val counts = jdbc.queryForObject(BASE + FILTERED + "SELECT count(*) AS total, count(DISTINCT account_id) AS pharmacies, count(*) FILTER (WHERE status IN ('open','partially_fulfilled')) AS pending FROM filtered", params) { rs, _ -> Triple(rs.getLong("total"), rs.getLong("pharmacies"), rs.getLong("pending")) }!!
        val rows = jdbc.query(BASE + FILTERED + """
            SELECT f.*, p.product_name, v.variant_name, h.request_status AS courier_status,
                COALESCE((SELECT SUM(e.quantity) FROM order_request_execution e WHERE e.tenant_id=f.tenant_id AND e.order_request_id=f.order_request_id AND e.execution_status='reserved'),0) AS reserved,
                MIN(f.created_at) OVER (PARTITION BY f.account_id) AS oldest
            FROM filtered f JOIN product_variant v ON v.tenant_id=f.tenant_id AND v.product_variant_id=f.product_variant_id
            JOIN product p ON p.tenant_id=v.tenant_id AND p.product_id=v.product_id
            LEFT JOIN courier_request_header h ON h.tenant_id=f.tenant_id AND h.courier_request_id=f.courier_request_id
            ORDER BY oldest, f.account_id, f.created_at, f.order_request_id LIMIT :size OFFSET :offset
        """, params) { rs, _ ->
            val created = rs.getTimestamp("created_at").toInstant()
            OrderOverviewLineDto(rs.getObject("order_request_id", UUID::class.java), rs.getObject("account_id", UUID::class.java), rs.getString("account_name"),
                rs.getObject("product_variant_id", UUID::class.java), rs.getString("product_name"), rs.getString("variant_name"),
                rs.getInt("requested_quantity"), rs.getInt("fulfilled_quantity"), rs.getInt("requested_quantity") - rs.getInt("fulfilled_quantity"),
                rs.getInt("reserved"), rs.getString("follow_up_method"), rs.getString("status"), created, from != null && created < from,
                rs.getObject("courier_request_id", UUID::class.java), rs.getString("courier_status"), rs.getString("memo"))
        }
        return OrderOverviewDto(rows, counts.second, counts.third, previous, query.page, query.size, counts.first, ((counts.first + query.size - 1) / query.size).toInt())
    }
    private companion object {
        const val BASE = """
            WITH visible AS (
                SELECT o.*, a.account_name FROM restock_backorder o
                JOIN account a ON a.tenant_id=o.tenant_id AND a.account_id=o.account_id
                WHERE o.tenant_id=:tenant AND (:admin OR a.current_owner_user_id=:user)
                  AND (CAST(:account AS uuid) IS NULL OR o.account_id=:account)
                  AND (:search='' OR a.account_name ILIKE '%' || :search || '%')
            )
        """
        const val FILTERED = """
            , filtered AS (SELECT * FROM visible WHERE
              (((CAST(:from AS timestamptz) IS NULL OR created_at>=:from) AND (CAST(:to AS timestamptz) IS NULL OR created_at<:to))
                OR (:previous AND :status<>'fulfilled' AND CAST(:from AS timestamptz) IS NOT NULL AND created_at<:from AND status IN ('open','partially_fulfilled')))
              AND (:status='all' OR (:status='pending' AND status IN ('open','partially_fulfilled')) OR (:status='fulfilled' AND status='fulfilled'))
            )
        """
    }
}
