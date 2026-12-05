package com.pharmacy.backend.audit.repository

import com.pharmacy.backend.audit.entity.AuditEventEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface AuditEventRepository : JpaRepository<AuditEventEntity, UUID> {
    @Query(
        value = """
        SELECT pg_advisory_xact_lock(
            hashtextextended(CAST(:tenantId AS text) || ':' || :action || ':' || :idempotencyKey, 0)
        ) IS NULL
        """,
        nativeQuery = true,
    )
    fun acquireIdempotencyLock(
        @Param("tenantId") tenantId: UUID,
        @Param("action") action: String,
        @Param("idempotencyKey") idempotencyKey: String,
    ): Boolean

    fun findAllByTenantIdAndIdempotencyKey(tenantId: UUID, idempotencyKey: String): List<AuditEventEntity>

    fun findByTenantIdAndActionAndIdempotencyKey(
        tenantId: UUID,
        action: String,
        idempotencyKey: String,
    ): AuditEventEntity?

    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<AuditEventEntity>

    fun findAllByTenantIdAndActionAndEntityTypeAndEntityIdInOrderByOccurredAtDesc(
        tenantId: UUID,
        action: String,
        entityType: String,
        entityIds: Collection<UUID>,
    ): List<AuditEventEntity>

    fun findAllByTenantIdAndActionAndEntityTypeAndEntityIdOrderByOccurredAtDesc(
        tenantId: UUID,
        action: String,
        entityType: String,
        entityId: UUID,
    ): List<AuditEventEntity>

    fun findByTenantIdAndIdAndAction(
        tenantId: UUID,
        id: UUID,
        action: String,
    ): AuditEventEntity?

    @Query(
        value = """
            SELECT
              event.*,
              event.metadata_json ->> '_payload_hash' AS payloadhash,
              CAST(NULLIF(event.metadata_json ->> '_result_reference_id', '') AS uuid) AS resultreferenceid
            FROM audit_log event
            JOIN stock_location location
              ON location.tenant_id = event.tenant_id
             AND location.stock_location_id = event.target_id
            WHERE event.tenant_id = :tenantId
              AND event.action_code = :action
              AND event.target_type = 'stock_location'
              AND (:locationType = '' OR location.location_type = :locationType)
              AND (:stockLocationId = '' OR event.target_id = CAST(:stockLocationId AS uuid))
              AND (:fromAt = '' OR event.occurred_at >= CAST(:fromAt AS timestamptz))
              AND (:toAt = '' OR event.occurred_at < CAST(:toAt AS timestamptz))
            ORDER BY event.occurred_at DESC, event.audit_log_id DESC
        """,
        countQuery = """
            SELECT COUNT(*)
            FROM audit_log event
            JOIN stock_location location
              ON location.tenant_id = event.tenant_id
             AND location.stock_location_id = event.target_id
            WHERE event.tenant_id = :tenantId
              AND event.action_code = :action
              AND event.target_type = 'stock_location'
              AND (:locationType = '' OR location.location_type = :locationType)
              AND (:stockLocationId = '' OR event.target_id = CAST(:stockLocationId AS uuid))
              AND (:fromAt = '' OR event.occurred_at >= CAST(:fromAt AS timestamptz))
              AND (:toAt = '' OR event.occurred_at < CAST(:toAt AS timestamptz))
        """,
        nativeQuery = true,
    )
    fun findInventoryCountHistory(
        @Param("tenantId") tenantId: UUID,
        @Param("action") action: String,
        @Param("locationType") locationType: String,
        @Param("stockLocationId") stockLocationId: String,
        @Param("fromAt") fromAt: String,
        @Param("toAt") toAt: String,
        pageable: Pageable,
    ): Page<AuditEventEntity>
}
