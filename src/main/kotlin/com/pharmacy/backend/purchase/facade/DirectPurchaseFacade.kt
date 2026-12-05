package com.pharmacy.backend.purchase.facade

import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.purchase.dto.CompleteDirectPurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import com.pharmacy.backend.purchase.service.DirectPurchaseService
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class DirectPurchaseFacade(
    private val service: DirectPurchaseService,
) {
    fun complete(command: CompleteDirectPurchaseCommandDto): PurchaseTransactionDto =
        service.complete(command)

    fun list(actor: ActorDto, page: Int, size: Int): PageResultDto<PurchaseTransactionDto> =
        service.list(actor, page, size)

    fun get(actor: ActorDto, transactionId: UUID): PurchaseTransactionDto =
        service.get(actor, transactionId)

    fun statement(actor: ActorDto, transactionId: UUID): PurchaseStatementDto =
        service.statement(actor, transactionId)
}
