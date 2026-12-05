package com.pharmacy.backend.workflow.controller.response

import com.pharmacy.backend.workflow.dto.TenantWorkflowStatusDto
import java.util.UUID

data class TenantWorkflowStatusResponse(
    val id: UUID,
    val workflowType: String,
    val statusCode: String,
    val displayNameKo: String,
    val displayOrder: Int,
    val colorToken: String?,
) {
    companion object {
        fun from(dto: TenantWorkflowStatusDto): TenantWorkflowStatusResponse =
            TenantWorkflowStatusResponse(
                id = dto.id,
                workflowType = dto.workflowType,
                statusCode = dto.statusCode,
                displayNameKo = dto.displayNameKo,
                displayOrder = dto.displayOrder,
                colorToken = dto.colorToken,
            )
    }
}
