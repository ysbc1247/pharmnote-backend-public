package com.pharmacy.backend.audit.repository

import com.pharmacy.backend.audit.dto.AuditHistoryItemDto
import com.pharmacy.backend.audit.dto.AuditHistoryScope
import com.pharmacy.backend.audit.service.AuditHistoryProjection
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class AuditHistoryRepository(
    private val jdbcTemplate: JdbcTemplate,
    private val projection: AuditHistoryProjection,
) {
    fun page(tenantId: UUID, from: Instant, until: Instant, beforeAt: Instant?, beforeId: UUID?, size: Int, scope: AuditHistoryScope = AuditHistoryScope.Global): List<AuditHistoryItemDto> {
        val cursorClause = if (beforeAt == null) "" else "AND (e.occurred_at, e.audit_log_id) < (?, ?)"
        val args = mutableListOf<Any>(tenantId, Timestamp.from(from), Timestamp.from(until))
        args.addAll(scopeArguments(scope))
        if (beforeAt != null) { args.add(Timestamp.from(beforeAt)); args.add(requireNotNull(beforeId)) }
        args.add(size)
        return jdbcTemplate.query(
            """SELECT e.audit_log_id,e.actor_user_id,u.name AS actor_name,e.action_code,e.event_category,e.outcome,
                e.target_type,e.target_id,e.correlation_id,e.occurred_at,e.data_classification,
                e.payload_schema_version,e.metadata_json::text
                FROM audit_log e LEFT JOIN application_user u ON u.tenant_id=e.tenant_id AND u.user_id=e.actor_user_id
                WHERE e.tenant_id=? AND e.occurred_at>=? AND e.occurred_at<?
                  AND e.data_classification='standard' ${scopeSql(scope)} $cursorClause
                ORDER BY e.occurred_at DESC,e.audit_log_id DESC LIMIT ?""",
            { row, _ ->
                val action = row.getString("action_code")
                AuditHistoryItemDto(
                    id=row.getObject("audit_log_id",UUID::class.java),
                    actorUserId=row.getObject("actor_user_id",UUID::class.java), actorName=row.getString("actor_name"),
                    action=action,eventCategory=row.getString("event_category"),outcome=row.getString("outcome"),
                    entityType=row.getString("target_type"),entityId=row.getObject("target_id",UUID::class.java),
                    correlationId=row.getString("correlation_id"),occurredAt=row.getTimestamp("occurred_at").toInstant(),
                    dataClassification="standard",summary=projection.summary(action),
                    changes=projection.changes(action,row.getString("payload_schema_version"),row.getString("metadata_json")),
                )
            }, *args.toTypedArray(),
        )
    }

    fun restrictedAvailable(tenantId: UUID, from: Instant, until: Instant, scope: AuditHistoryScope = AuditHistoryScope.Global): Boolean {
        val args=mutableListOf<Any>(tenantId,Timestamp.from(from),Timestamp.from(until))
        args.addAll(scopeArguments(scope))
        return jdbcTemplate.queryForObject(
            """SELECT EXISTS(SELECT 1 FROM audit_log e WHERE e.tenant_id=? AND e.occurred_at>=? AND e.occurred_at<?
                AND e.data_classification<>'standard' ${scopeSql(scope)})""",
            Boolean::class.java,*args.toTypedArray(),
        ) == true
    }

    fun productExists(tenantId: UUID, productId: UUID): Boolean = jdbcTemplate.queryForObject(
        "SELECT EXISTS(SELECT 1 FROM product WHERE tenant_id=? AND product_id=?)",Boolean::class.java,tenantId,productId,
    ) == true

    fun userExists(tenantId: UUID, userId: UUID): Boolean = jdbcTemplate.queryForObject(
        "SELECT EXISTS(SELECT 1 FROM application_user WHERE tenant_id=? AND user_id=?)", Boolean::class.java, tenantId, userId,
    ) == true

    private fun scopeArguments(scope: AuditHistoryScope): List<Any> = when (scope) {
        AuditHistoryScope.Global -> emptyList()
        is AuditHistoryScope.Product -> List(4) { scope.id }
        is AuditHistoryScope.User -> listOf(scope.id, scope.id.toString())
    }

    private fun scopeSql(scope: AuditHistoryScope): String = when (scope) {
        AuditHistoryScope.Global -> ""
        is AuditHistoryScope.User -> """
            AND ((e.target_type='application_user' AND e.target_id=?)
              OR (e.target_type='user_invitation' AND e.metadata_json->>'user_id'=?))
        """
        is AuditHistoryScope.Product -> """
        AND ((e.target_type='product' AND e.target_id=?)
          OR (e.target_type='product_variant' AND e.target_id IN
              (SELECT v.product_variant_id FROM product_variant v WHERE v.tenant_id=e.tenant_id AND v.product_id=?))
          OR (e.target_type IN ('pack_unit','product_pack_unit') AND e.target_id IN
              (SELECT p.product_pack_unit_id FROM product_pack_unit p JOIN product_variant v
                ON v.tenant_id=p.tenant_id AND v.product_variant_id=p.product_variant_id
               WHERE p.tenant_id=e.tenant_id AND v.product_id=?))
          OR (e.target_type='product_price' AND e.target_id IN
              (SELECT p.product_price_id FROM product_price p WHERE p.tenant_id=e.tenant_id AND p.product_id=?)))
    """
    }
}
