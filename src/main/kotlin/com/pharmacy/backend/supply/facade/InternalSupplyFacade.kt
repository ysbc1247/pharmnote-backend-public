package com.pharmacy.backend.supply.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.supply.dto.CreateInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyDto
import com.pharmacy.backend.supply.dto.PostInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReceiveInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReverseInternalSupplyCommandDto
import com.pharmacy.backend.supply.service.InternalSupplyService
import org.springframework.stereotype.Component

@Component
class InternalSupplyFacade(
    private val internalSupplyService: InternalSupplyService,
) {
    fun create(command: CreateInternalSupplyCommandDto): InternalSupplyDto =
        internalSupplyService.create(command)

    fun post(command: PostInternalSupplyCommandDto): InternalSupplyDto =
        internalSupplyService.post(command)

    fun receive(command: ReceiveInternalSupplyCommandDto): InternalSupplyDto =
        internalSupplyService.receive(command)

    fun reverse(command: ReverseInternalSupplyCommandDto): InternalSupplyDto =
        internalSupplyService.reverse(command)

    fun list(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<InternalSupplyDto> =
        internalSupplyService.list(actor, query)
}
