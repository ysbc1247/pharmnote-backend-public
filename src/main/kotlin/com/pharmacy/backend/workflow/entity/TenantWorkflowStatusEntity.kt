package com.pharmacy.backend.workflow.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "tenant_workflow_status")
class TenantWorkflowStatusEntity(
    @Id
    @Column(name = "workflow_status_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "workflow_type", nullable = false)
    val workflowType: String,

    @Column(name = "status_code", nullable = false)
    val statusCode: String,

    @Column(name = "display_name_override")
    val displayNameKo: String,

    @Column(name = "display_order_override")
    val displayOrder: Int,

    @Column(name = "color_token_override")
    val colorToken: String?,

    @Column(name = "active", nullable = false)
    val active: Boolean,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    val updatedAt: Instant,

    @Version
    @Column(name = "version", nullable = false)
    val entityVersion: Long,

    @Column(name = "visible_in_default_filter_override")
    val visibleInDefaultFilterOverride: Boolean? = null,

    @Column(name = "change_reason", nullable = false)
    val changeReason: String,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    val updatedByUserId: UUID,
)
