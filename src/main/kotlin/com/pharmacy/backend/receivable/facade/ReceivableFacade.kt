package com.pharmacy.backend.receivable.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.receivable.dto.ReceivableLedgerDto
import com.pharmacy.backend.receivable.service.ReceivableService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class ReceivableFacade(
    private val receivableService: ReceivableService,
) {
    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<ReceivableLedgerDto> =
        receivableService.list(actor, accountId, query)
}
