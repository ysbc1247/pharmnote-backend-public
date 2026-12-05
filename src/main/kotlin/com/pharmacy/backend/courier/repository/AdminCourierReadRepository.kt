package com.pharmacy.backend.courier.repository

import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.courier.dto.AdminCourierListQueryDto
import com.pharmacy.backend.courier.dto.AdminCourierOverviewDto
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class AdminCourierReadRepository(private val jdbc: NamedParameterJdbcTemplate) {
    fun listIds(tenantId: UUID, query: AdminCourierListQueryDto, from: Instant, to: Instant): PageResultDto<UUID> {
        val params = mapOf("tenant" to tenantId, "status" to query.status?.trim().orEmpty(),
            "rep" to query.salesRepUserId, "account" to query.accountId, "from" to Timestamp.from(from),
            "to" to Timestamp.from(to), "search" to query.search?.trim().orEmpty(),
            "shortage" to query.stockShortageOnly, "limit" to query.size, "offset" to query.page.toLong() * query.size)
        val count = jdbc.queryForObject(SHORTAGES + "SELECT count(*) " + FILTERED, params, Long::class.java) ?: 0
        val ids = jdbc.query(SHORTAGES + "SELECT r.courier_request_id " + FILTERED +
            " ORDER BY r.requested_at DESC,r.courier_request_id DESC LIMIT :limit OFFSET :offset", params) { rs, _ -> rs.getObject(1, UUID::class.java) }
        return PageResultDto(ids, query.page, query.size, count, ((count + query.size - 1) / query.size).toInt())
    }

    fun shortageCounts(tenantId: UUID, requestIds: List<UUID>): Map<UUID, Int> = requestIds.chunked(100).flatMap { ids ->
        jdbc.query(SHORTAGES.replace("AND d.active", "AND d.active AND r.courier_request_id IN (:ids)") + "SELECT courier_request_id,variant_count FROM shortages",
            mapOf("tenant" to tenantId, "ids" to ids)) { rs, _ -> rs.getObject(1, UUID::class.java) to rs.getInt(2) }
    }.toMap()

    fun stockAvailability(tenantId: UUID, requestId: UUID): List<com.pharmacy.backend.courier.dto.CourierStockAvailabilityDto> =
        jdbc.query("""
            SELECT d.product_variant_id, SUM(d.requested_quantity) AS requested_quantity,
                CASE WHEN r.fulfillment_stock_location_id IS NULL THEN NULL
                     ELSE COALESCE(b.quantity, 0) END AS current_stock_quantity
            FROM courier_request_header r
            JOIN courier_request_detail d USING (tenant_id, courier_request_id)
            LEFT JOIN stock_balance b ON b.tenant_id = r.tenant_id
                AND b.stock_location_id = r.fulfillment_stock_location_id
                AND b.product_variant_id = d.product_variant_id
            WHERE r.tenant_id = :tenant AND r.courier_request_id = :request
                AND r.fulfillment_source_type = 'tenant_central'
                AND r.request_status IN ('requested', 'in_review', 'revision_requested') AND d.active
            GROUP BY d.product_variant_id, r.fulfillment_stock_location_id, b.quantity
            ORDER BY d.product_variant_id
        """, mapOf("tenant" to tenantId, "request" to requestId)) { rs, _ ->
            val requested = rs.getLong("requested_quantity")
            val current = rs.getObject("current_stock_quantity", Integer::class.java)?.toInt()
            com.pharmacy.backend.courier.dto.CourierStockAvailabilityDto(
                rs.getObject("product_variant_id", UUID::class.java), requested, current,
                current?.let { (requested - it).coerceAtLeast(0) },
            )
        }

    fun overview(tenantId: UUID, businessDate: LocalDate, from: Instant, to: Instant): AdminCourierOverviewDto = jdbc.queryForObject(
        SHORTAGES + """
        SELECT count(*) FILTER (WHERE r.request_status='requested') AS requested,
            count(*) FILTER (WHERE r.request_status='in_review') AS reviewing,
            count(*) FILTER (WHERE r.request_status='completed' AND r.completed_at>=:from AND r.completed_at<:to) AS completed,
            count(*) FILTER (WHERE r.request_status='revision_requested') AS revision,
            count(*) FILTER (WHERE s.variant_count>0) AS shortage
        FROM courier_request_header r LEFT JOIN shortages s USING (courier_request_id)
        WHERE r.tenant_id=:tenant AND r.fulfillment_source_type='tenant_central'
        """, mapOf("tenant" to tenantId, "from" to Timestamp.from(from), "to" to Timestamp.from(to))) { rs, _ ->
        AdminCourierOverviewDto(businessDate, from, to, rs.getLong("requested"), rs.getLong("reviewing"),
            rs.getLong("completed"), rs.getLong("revision"), rs.getLong("shortage"))
    }

    companion object {
        // Aggregate by Variant before comparing: multiple draft lines must not understate required stock.
        private const val SHORTAGES = """
            WITH needed AS (
                SELECT r.courier_request_id,r.fulfillment_stock_location_id,d.product_variant_id,SUM(d.requested_quantity) AS quantity
                FROM courier_request_header r JOIN courier_request_detail d USING (tenant_id,courier_request_id)
                WHERE r.tenant_id=:tenant AND r.fulfillment_source_type='tenant_central'
                  AND r.request_status IN ('requested','in_review','revision_requested') AND d.active
                GROUP BY r.courier_request_id,r.fulfillment_stock_location_id,d.product_variant_id
            ), shortages AS (
                SELECT n.courier_request_id,COUNT(*) AS variant_count
                FROM needed n LEFT JOIN stock_balance b ON b.tenant_id=:tenant
                  AND b.stock_location_id=n.fulfillment_stock_location_id AND b.product_variant_id=n.product_variant_id
                WHERE COALESCE(b.quantity,0)<n.quantity GROUP BY n.courier_request_id
            )
        """
        private const val FILTERED = """
            FROM courier_request_header r
            JOIN account a ON a.tenant_id=r.tenant_id AND a.account_id=r.account_id
            JOIN application_user u ON u.tenant_id=r.tenant_id AND u.user_id=r.requested_by_user_id
            LEFT JOIN shortages s USING (courier_request_id)
            WHERE r.tenant_id=:tenant AND r.fulfillment_source_type='tenant_central'
              AND (:status='' OR r.request_status=:status)
              AND (CAST(:rep AS uuid) IS NULL OR r.requested_by_user_id=:rep)
              AND (CAST(:account AS uuid) IS NULL OR r.account_id=:account)
              AND r.requested_at>=:from AND r.requested_at<:to
              AND (NOT :shortage OR s.variant_count>0)
              AND (:search='' OR r.courier_request_no ILIKE '%' || :search || '%'
                OR a.account_name ILIKE '%' || :search || '%' OR u.name ILIKE '%' || :search || '%')
        """
    }
}
