package com.pharmacy.backend.audit.mapper

import com.pharmacy.backend.audit.dto.AuditEventDto
import com.pharmacy.backend.audit.entity.AuditEventEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface AuditEventMapper {
    fun toDto(entity: AuditEventEntity): AuditEventDto
}
