package com.pharmacy.backend.receivable.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.receivable.dto.InitialReceivableCommandDto
import com.pharmacy.backend.receivable.dto.InitialReceivableRegisteredDto
import com.pharmacy.backend.receivable.dto.InitialReceivableStatusDto
import com.pharmacy.backend.receivable.service.InitialReceivableService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class InitialReceivableFacade(
    private val initialReceivableService: InitialReceivableService,
) {
    fun get(actor: ActorDto, accountId: UUID): InitialReceivableStatusDto =
        initialReceivableService.get(actor, accountId)

    fun create(command: InitialReceivableCommandDto): InitialReceivableRegisteredDto =
        initialReceivableService.create(command)
}
