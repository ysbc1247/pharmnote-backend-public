package com.pharmacy.backend.workflow.repository

import com.pharmacy.backend.workflow.entity.TenantWorkflowStatusEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface TenantWorkflowStatusRepository :
    JpaRepository<TenantWorkflowStatusEntity, UUID> {
    fun findAllByTenantIdAndActiveTrueOrderByWorkflowTypeAscDisplayOrderAsc(
        tenantId: UUID,
    ): List<TenantWorkflowStatusEntity>

    fun findAllByTenantIdAndWorkflowTypeAndActiveTrueOrderByDisplayOrderAsc(
        tenantId: UUID,
        workflowType: String,
    ): List<TenantWorkflowStatusEntity>
}
