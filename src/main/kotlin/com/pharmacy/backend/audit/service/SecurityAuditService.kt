package com.pharmacy.backend.audit.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.dto.CatalogAuditSnapshotDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.audit.entity.AuditEventEntity
import com.pharmacy.backend.common.web.CorrelationIdHolder
import java.time.Clock
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SecurityAuditService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val clock: Clock,
    private val auditEventRepository: AuditEventRepository,
) {

    /** Keep the confidential command root/reason and a linked safe projection atomic. */
    @Transactional
    fun recordCatalog(
        command: SecurityAuditCommandDto,
        before: CatalogAuditSnapshotDto?,
        after: CatalogAuditSnapshotDto?,
    ): AuditEventEntity {
        require(command.action in AuditHistoryProjection.SAFE_CATALOG_ACTIONS)
        command.idempotencyKey?.let { key ->
            auditEventRepository.acquireIdempotencyLock(command.tenantId,command.action,key)
            auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(command.tenantId,command.action,key)?.let { existing ->
                if (command.payloadHash == null || existing.payloadHash != command.payloadHash ||
                    existing.actorUserId != command.actorUserId || existing.entityType != command.entityType || existing.entityId != command.entityId) {
                    throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                }
                return existing
            }
        }
        val previous=before?.fields().orEmpty()
        val current=after?.fields().orEmpty()
        val safe=linkedMapOf<String,String>()
        (previous.keys + current.keys).forEach { field ->
            if (previous[field] != current[field]) {
                previous[field]?.let { safe["before_$field"]=it }
                current[field]?.let { safe["after_$field"]=it }
            }
        }
        val root=record(command.copy(metadata=command.metadata + safe))
        val child=AuditEventEntity(
            id=UUID.randomUUID(),tenantId=command.tenantId,actorUserId=command.actorUserId,
            action=command.action+".summary",entityType=command.entityType,entityId=root.entityId,
            correlationId=root.correlationId,metadata=safe,occurredAt=root.occurredAt,
            parentAuditLogId=root.id,eventCategory="master_data",
            payloadSchemaVersion=AuditHistoryProjection.SAFE_CATALOG_VERSION,dataClassification="standard",
        )
        jpaInsertRepository.insert(child)
        return root
    }

    @Transactional
    fun record(command: SecurityAuditCommandDto): AuditEventEntity {
        val eventId = UUID.randomUUID()
        val jwt = (org.springframework.security.core.context.SecurityContextHolder.getContext().authentication as? org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken)?.token
        val persistedMetadata = command.metadata.toMutableMap().apply {
            if (jwt?.getClaim<Boolean>("impersonation") == true) {
                put("masterkey_actor_user_id", requireNotNull(jwt.getClaimAsString("master_user_id")))
                put("masterkey_actor_tenant_id", requireNotNull(jwt.getClaimAsString("master_tenant_id")))
                put("masterkey_session_id", requireNotNull(jwt.getClaimAsString("session_id")))
                put("effective_user_id", requireNotNull(jwt.subject))
            }
            command.payloadHash?.let { put("_payload_hash", it) }
            command.resultReferenceId?.let { put("_result_reference_id", it.toString()) }
        }
        val event = AuditEventEntity(
                id = eventId,
                tenantId = command.tenantId,
                actorUserId = command.actorUserId,
                action = command.action,
                entityType = command.entityType,
                entityId = command.entityId ?: eventId,
                correlationId = CorrelationIdHolder.getRequired(),
                metadata = persistedMetadata,
                occurredAt = clock.instant(),
                idempotencyKey = command.idempotencyKey,
                payloadHash = command.payloadHash,
                resultReferenceId = command.resultReferenceId,
            )
        jpaInsertRepository.insert(
            event,
        )
        return event
    }
}
