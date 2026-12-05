package com.pharmacy.backend.workflow.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.workflow.dto.TenantWorkflowStatusDto
import com.pharmacy.backend.workflow.service.TenantWorkflowStatusService
import org.springframework.stereotype.Component

@Component
class TenantWorkflowStatusFacade(
    private val tenantWorkflowStatusService: TenantWorkflowStatusService,
) {
    fun list(
        actor: ActorDto,
        workflowType: String?,
    ): List<TenantWorkflowStatusDto> =
        tenantWorkflowStatusService.list(actor, workflowType)
}
