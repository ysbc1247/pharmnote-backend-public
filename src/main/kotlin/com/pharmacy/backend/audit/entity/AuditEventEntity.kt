package com.pharmacy.backend.audit.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.Formula
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "audit_log")
class AuditEventEntity(
    @Id
    @Column(name = "audit_log_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "actor_user_id")
    val actorUserId: UUID?,

    @Column(name = "action_code", nullable = false)
    val action: String,

    @Column(name = "target_type", nullable = false)
    val entityType: String,

    @Column(name = "target_id", nullable = false)
    val entityId: UUID,

    @Column(name = "correlation_id", nullable = false)
    val correlationId: String,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata_json", columnDefinition = "jsonb")
    val metadata: Map<String, String>,

    @Column(name = "occurred_at", nullable = false)
    val occurredAt: Instant,

    @Column(name = "idempotency_key")
    val idempotencyKey: String? = null,

    @Formula("metadata_json ->> '_payload_hash'")
    val payloadHash: String? = null,

    @Formula("CAST(NULLIF(metadata_json ->> '_result_reference_id', '') AS uuid)")
    val resultReferenceId: UUID? = null,

    @Column(name = "parent_audit_log_id")
    val parentAuditLogId: UUID? = null,

    @Column(name = "event_category", nullable = false)
    val eventCategory: String = if (action.startsWith("auth.")) "identity_access" else "business_transaction",

    @Column(nullable = false)
    val outcome: String = "success",

    @Column(name = "actor_type", nullable = false)
    val actorType: String = if (actorUserId == null) "system" else "user",

    @Column(name = "request_id", nullable = false)
    val requestId: String = "request:$id",

    @Column(name = "payload_schema_version", nullable = false)
    val payloadSchemaVersion: String = "1.0",

    @Column(name = "data_classification", nullable = false)
    val dataClassification: String = "confidential",

    @Column(name = "retention_class", nullable = false)
    val retentionClass: String = "business_audit_10y",

    @Column(name = "retention_until", nullable = false)
    val retentionUntil: LocalDate = occurredAt.atZone(java.time.ZoneOffset.UTC).toLocalDate().plusYears(10),

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = occurredAt,
)
