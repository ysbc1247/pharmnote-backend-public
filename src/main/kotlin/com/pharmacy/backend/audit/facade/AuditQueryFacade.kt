package com.pharmacy.backend.audit.facade

import com.pharmacy.backend.audit.dto.AuditHistoryPageDto
import com.pharmacy.backend.audit.dto.AuditHistoryQueryDto
import com.pharmacy.backend.audit.service.AuditQueryService
import com.pharmacy.backend.common.security.ActorDto
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class AuditQueryFacade(private val auditQueryService: AuditQueryService) {
    fun list(actor: ActorDto, query: AuditHistoryQueryDto): AuditHistoryPageDto = auditQueryService.list(actor,query)
    fun listProduct(actor: ActorDto, productId: UUID, query: AuditHistoryQueryDto): AuditHistoryPageDto = auditQueryService.list(actor,query,productId)
}
