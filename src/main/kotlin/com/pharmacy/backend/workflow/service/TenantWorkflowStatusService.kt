package com.pharmacy.backend.workflow.service

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.workflow.dto.TenantWorkflowStatusDto
import com.pharmacy.backend.workflow.mapper.TenantWorkflowStatusMapper
import com.pharmacy.backend.workflow.repository.TenantWorkflowStatusRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TenantWorkflowStatusService(
    private val tenantWorkflowStatusRepository: TenantWorkflowStatusRepository,
    private val tenantWorkflowStatusMapper: TenantWorkflowStatusMapper,
    private val authorizationService: AuthorizationService,
) {

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        workflowType: String?,
    ): List<TenantWorkflowStatusDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val normalizedType = workflowType?.trim()?.takeIf(String::isNotBlank)
        val statuses = if (normalizedType == null) {
            tenantWorkflowStatusRepository
                .findAllByTenantIdAndActiveTrueOrderByWorkflowTypeAscDisplayOrderAsc(
                    actor.tenantId,
                )
        } else {
            tenantWorkflowStatusRepository
                .findAllByTenantIdAndWorkflowTypeAndActiveTrueOrderByDisplayOrderAsc(
                    actor.tenantId,
                    normalizedType,
                )
        }
        return statuses.map(tenantWorkflowStatusMapper::toDto)
    }
}
