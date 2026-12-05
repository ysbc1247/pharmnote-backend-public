package com.pharmacy.backend.dashboard.repository

import com.pharmacy.backend.dashboard.dto.OperationalOverviewDto
import com.pharmacy.backend.dashboard.dto.OwnerLoadDto
import com.pharmacy.backend.dashboard.dto.RecentTransferDto
import java.sql.Date
import java.time.LocalDate
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class OperationalOverviewRepository(private val jdbc: NamedParameterJdbcTemplate) {
    fun get(tenantId: UUID, today: LocalDate): OperationalOverviewDto {
        val end = today.plusDays(6)
        val params = MapSqlParameterSource()
            .addValue("tenantId", tenantId)
            .addValue("today", Date.valueOf(today))
            .addValue("windowEnd", Date.valueOf(end))
        val counts = requireNotNull(jdbc.queryForObject(
            """
            WITH current_prices AS (
                SELECT DISTINCT product_id FROM product_price
                WHERE tenant_id = :tenantId AND effective_from <= :today
                  AND (effective_to IS NULL OR effective_to >= :today)
            ), product_readiness AS (
                SELECT p.product_id, cp.product_id IS NOT NULL AS has_price,
                    NULLIF(BTRIM(p.product_name), '') IS NOT NULL
                    AND NULLIF(BTRIM(p.base_unit_code), '') IS NOT NULL
                    AND cp.product_id IS NOT NULL
                    AND EXISTS (
                        SELECT 1 FROM product_variant v
                        WHERE v.tenant_id = :tenantId AND v.product_id = p.product_id AND v.active
                    ) AND NOT EXISTS (
                        SELECT 1 FROM product_variant v
                        WHERE v.tenant_id = :tenantId AND v.product_id = p.product_id AND v.active
                          AND NOT EXISTS (
                              SELECT 1 FROM product_pack_unit u
                              WHERE u.tenant_id = :tenantId AND u.product_variant_id = v.product_variant_id
                                AND u.active AND u.base_quantity = 1
                          )
                    ) AS ready
                FROM product p LEFT JOIN current_prices cp ON cp.product_id = p.product_id
                WHERE p.tenant_id = :tenantId AND p.active
            )
            SELECT
                (SELECT COUNT(*) FROM application_user WHERE tenant_id = :tenantId AND status = 'active') AS "activeUserCount",
                (SELECT COUNT(*) FROM application_user WHERE tenant_id = :tenantId AND status = 'locked') AS "lockedUserCount",
                (SELECT COUNT(*) FROM application_user WHERE tenant_id = :tenantId AND status = 'pending_activation') AS "pendingActivationUserCount",
                (SELECT COUNT(*) FROM account WHERE tenant_id = :tenantId AND active) AS "activeAccountCount",
                (SELECT COUNT(*) FROM account WHERE tenant_id = :tenantId AND NOT active) AS "inactiveAccountCount",
                (SELECT COUNT(*) FROM application_user u WHERE u.tenant_id = :tenantId AND u.status = 'active'
                    AND EXISTS (SELECT 1 FROM application_user_role r WHERE r.tenant_id = :tenantId
                        AND r.user_id = u.user_id AND r.role_code = 'sales_rep')) AS "salesRepCount",
                (SELECT COUNT(*) FROM product_readiness) AS "activeProductCount",
                (SELECT COUNT(*) FROM supplier WHERE tenant_id = :tenantId AND active) AS "activeSupplierCount",
                (SELECT COUNT(*) FROM supplier WHERE tenant_id = :tenantId AND active AND courier_direct_enabled) AS "courierSupplierCount",
                (SELECT COUNT(*) FROM visit_schedule WHERE tenant_id = :tenantId AND status = 'scheduled'
                    AND planned_visit_date BETWEEN :today AND :windowEnd) AS "upcomingVisitCount",
                (SELECT COUNT(*) FROM visit_schedule WHERE tenant_id = :tenantId AND status = 'scheduled'
                    AND planned_visit_date < :today) AS "overdueVisitCount",
                (SELECT COUNT(*) FROM product_readiness WHERE NOT ready) AS "notReadyProductCount",
                (SELECT COUNT(*) FROM product_readiness WHERE NOT has_price) AS "missingProductPriceCount",
                (SELECT COUNT(*) FROM supplier_product m WHERE m.tenant_id = :tenantId AND m.active
                    AND NOT EXISTS (SELECT 1 FROM supplier_product_price p WHERE p.tenant_id = :tenantId
                        AND p.supplier_product_id = m.supplier_product_id AND p.effective_from <= :today
                        AND (p.effective_to IS NULL OR p.effective_to >= :today))) AS "missingSupplierPriceCount",
                (SELECT COUNT(*) FROM product_price WHERE tenant_id = :tenantId AND effective_from > :today) AS "futureProductPriceCount",
                (SELECT COUNT(*) FROM supplier_product_price WHERE tenant_id = :tenantId AND effective_from > :today) AS "futureSupplierPriceCount"
            """.trimIndent(), params,
        ) { row, _ ->
            OperationalOverviewDto(
                businessDate = today,
                visitWindowEndDate = end,
                activeUserCount = row.getLong("activeUserCount"),
                lockedUserCount = row.getLong("lockedUserCount"),
                pendingActivationUserCount = row.getLong("pendingActivationUserCount"),
                activeAccountCount = row.getLong("activeAccountCount"),
                inactiveAccountCount = row.getLong("inactiveAccountCount"),
                salesRepCount = row.getLong("salesRepCount"),
                activeProductCount = row.getLong("activeProductCount"),
                activeSupplierCount = row.getLong("activeSupplierCount"),
                courierSupplierCount = row.getLong("courierSupplierCount"),
                upcomingVisitCount = row.getLong("upcomingVisitCount"),
                overdueVisitCount = row.getLong("overdueVisitCount"),
                notReadyProductCount = row.getLong("notReadyProductCount"),
                missingProductPriceCount = row.getLong("missingProductPriceCount"),
                missingSupplierPriceCount = row.getLong("missingSupplierPriceCount"),
                futureProductPriceCount = row.getLong("futureProductPriceCount"),
                futureSupplierPriceCount = row.getLong("futureSupplierPriceCount"),
                owners = emptyList(),
                recentTransfers = emptyList(),
            )
        })
        val owners = jdbc.query(
            """
            WITH accounts AS (
                SELECT current_owner_user_id, COUNT(*) AS amount FROM account
                WHERE tenant_id = :tenantId AND active GROUP BY current_owner_user_id
            ), schedules AS (
                SELECT owner_user_id, COUNT(*) AS amount FROM visit_schedule
                WHERE tenant_id = :tenantId AND status = 'scheduled' GROUP BY owner_user_id
            )
            SELECT u.user_id, u.name, COALESCE(a.amount, 0) AS account_count,
                   COALESCE(s.amount, 0) AS schedule_count
            FROM application_user u
            LEFT JOIN accounts a ON a.current_owner_user_id = u.user_id
            LEFT JOIN schedules s ON s.owner_user_id = u.user_id
            WHERE u.tenant_id = :tenantId AND u.status = 'active'
              AND EXISTS (SELECT 1 FROM application_user_role r WHERE r.tenant_id = :tenantId
                  AND r.user_id = u.user_id AND r.role_code = 'sales_rep')
            ORDER BY u.name, u.user_id
            """.trimIndent(), params,
        ) { row, _ ->
            OwnerLoadDto(row.getObject("user_id", UUID::class.java), row.getString("name"),
                row.getLong("account_count"), row.getLong("schedule_count"))
        }
        val transfers = jdbc.query(
            """
            SELECT t.account_transfer_id, t.account_id, a.account_name,
                   f.name AS from_name, u.name AS to_name, t.created_at
            FROM account_transfer t
            JOIN account a ON a.tenant_id = :tenantId AND a.account_id = t.account_id
            JOIN application_user f ON f.tenant_id = :tenantId AND f.user_id = t.from_user_id
            JOIN application_user u ON u.tenant_id = :tenantId AND u.user_id = t.to_user_id
            WHERE t.tenant_id = :tenantId
            ORDER BY t.created_at DESC, t.account_transfer_id DESC LIMIT 3
            """.trimIndent(), params,
        ) { row, _ ->
            RecentTransferDto(row.getObject("account_transfer_id", UUID::class.java),
                row.getObject("account_id", UUID::class.java), row.getString("account_name"),
                row.getString("from_name"), row.getString("to_name"), row.getTimestamp("created_at").toInstant())
        }
        return counts.copy(owners = owners, recentTransfers = transfers)
    }
}
