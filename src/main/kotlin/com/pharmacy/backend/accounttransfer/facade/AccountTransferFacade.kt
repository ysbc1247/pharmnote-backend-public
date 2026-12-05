package com.pharmacy.backend.accounttransfer.facade

import com.pharmacy.backend.accounttransfer.dto.AccountTransferDto
import com.pharmacy.backend.accounttransfer.dto.CreateAccountTransferCommandDto
import com.pharmacy.backend.accounttransfer.dto.AccountTransferPreviewDto
import com.pharmacy.backend.accounttransfer.service.AccountTransferService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class AccountTransferFacade(
    private val accountTransferService: AccountTransferService,
) {
    fun listTargets(actor: ActorDto, query: PageQueryDto) = accountTransferService.listTargets(actor, query)

    fun create(command: CreateAccountTransferCommandDto): AccountTransferDto =
        accountTransferService.create(command)

    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<AccountTransferDto> =
        accountTransferService.list(actor, accountId, query)

    fun get(actor: ActorDto, transferId: UUID): AccountTransferDto =
        accountTransferService.get(actor, transferId)

    fun preview(
        actor: ActorDto,
        accountId: UUID,
        toOwnerUserId: UUID,
    ): AccountTransferPreviewDto =
        accountTransferService.preview(actor, accountId, toOwnerUserId)
}
