package com.pharmacy.backend.workflow.mapper

import com.pharmacy.backend.workflow.dto.TenantWorkflowStatusDto
import com.pharmacy.backend.workflow.entity.TenantWorkflowStatusEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface TenantWorkflowStatusMapper {
    fun toDto(entity: TenantWorkflowStatusEntity): TenantWorkflowStatusDto
}
