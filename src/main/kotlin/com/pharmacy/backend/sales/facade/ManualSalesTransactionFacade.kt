package com.pharmacy.backend.sales.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.sales.dto.ManualSalesDraftRequest
import com.pharmacy.backend.sales.dto.PostManualSalesRequest
import com.pharmacy.backend.sales.service.ManualSalesTransactionService
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class ManualSalesTransactionFacade(private val service: ManualSalesTransactionService) {
    fun list(actor: ActorDto, status: String?, accountId: UUID?, page: PageQueryDto) = service.list(actor, status, accountId, page)
    fun get(actor: ActorDto, id: UUID) = service.get(actor, id)
    fun preview(actor: ActorDto, request: ManualSalesDraftRequest) = service.preview(actor, request)
    fun create(actor: ActorDto, request: ManualSalesDraftRequest) = service.create(actor, request)
    fun update(actor: ActorDto, id: UUID, request: ManualSalesDraftRequest) = service.update(actor, id, request)
    fun post(actor: ActorDto, id: UUID, request: PostManualSalesRequest) = service.post(actor, id, request)
}
