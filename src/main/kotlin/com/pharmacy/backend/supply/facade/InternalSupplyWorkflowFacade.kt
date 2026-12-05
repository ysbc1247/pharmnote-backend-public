package com.pharmacy.backend.supply.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.supply.dto.CentralSupplyConfigDto
import com.pharmacy.backend.supply.dto.CreateInternalSupplyDraftCommandDto
import com.pharmacy.backend.supply.dto.InternalReceivableAccountDto
import com.pharmacy.backend.supply.dto.InternalReceivableLedgerDto
import com.pharmacy.backend.supply.dto.InternalSupplyCatalogItemDto
import com.pharmacy.backend.supply.dto.InternalSupplyDto
import com.pharmacy.backend.supply.dto.InternalSupplyStateCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyStatementDto
import com.pharmacy.backend.supply.dto.PostInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReturnInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReverseInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.SubmitInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.UpdateCentralSupplyConfigCommandDto
import com.pharmacy.backend.supply.dto.UpdateInternalSupplyDraftCommandDto
import com.pharmacy.backend.supply.service.InternalSupplyService
import com.pharmacy.backend.supply.service.InternalSupplyWorkflowService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class InternalSupplyWorkflowFacade(
    private val workflowService: InternalSupplyWorkflowService,
    private val queryService: InternalSupplyService,
) {
    fun getConfig(actor: ActorDto): CentralSupplyConfigDto = workflowService.getConfig(actor)
    fun updateConfig(command: UpdateCentralSupplyConfigCommandDto): CentralSupplyConfigDto =
        workflowService.updateConfig(command)
    fun catalog(actor: ActorDto, search: String?): List<InternalSupplyCatalogItemDto> =
        workflowService.catalog(actor, search)
    fun createDraft(command: CreateInternalSupplyDraftCommandDto): InternalSupplyDto =
        workflowService.createDraft(command)
    fun updateDraft(command: UpdateInternalSupplyDraftCommandDto): InternalSupplyDto =
        workflowService.updateDraft(command)
    fun submit(command: SubmitInternalSupplyCommandDto): InternalSupplyDto = workflowService.submit(command)
    fun beginReview(command: InternalSupplyStateCommandDto): InternalSupplyDto = workflowService.beginReview(command)
    fun returnForCorrection(command: ReturnInternalSupplyCommandDto): InternalSupplyDto =
        workflowService.returnForCorrection(command)
    fun postImmediate(command: PostInternalSupplyCommandDto): InternalSupplyDto =
        workflowService.postImmediate(command)
    fun approve(command: PostInternalSupplyCommandDto): InternalSupplyDto = workflowService.approve(command)
    fun reverse(command: ReverseInternalSupplyCommandDto): InternalSupplyDto = workflowService.reverse(command)
    fun get(actor: ActorDto, supplyId: UUID): InternalSupplyDto = workflowService.get(actor, supplyId)
    fun statement(actor: ActorDto, supplyId: UUID): InternalSupplyStatementDto =
        workflowService.statement(actor, supplyId)
    fun list(actor: ActorDto, query: PageQueryDto): PageResultDto<InternalSupplyDto> =
        queryService.list(actor, query)
    fun listInternalReceivables(actor: ActorDto, page: Int, size: Int): PageResultDto<InternalReceivableAccountDto> =
        workflowService.listInternalReceivables(actor, page, size)
    fun internalReceivableLedger(
        actor: ActorDto,
        accountId: UUID,
        page: Int,
        size: Int,
    ): PageResultDto<InternalReceivableLedgerDto> =
        workflowService.internalReceivableLedger(actor, accountId, page, size)
}
