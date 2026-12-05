package com.pharmacy.backend.workflow.dto

import java.util.UUID

data class TenantWorkflowStatusDto(
    val id: UUID,
    val workflowType: String,
    val statusCode: String,
    val displayNameKo: String,
    val displayOrder: Int,
    val colorToken: String?,
)
