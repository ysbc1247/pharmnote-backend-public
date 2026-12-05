package com.pharmacy.backend.purchase.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.purchase.dto.CreatePurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PostPurchaseCommandDto
import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import com.pharmacy.backend.purchase.dto.ReversePurchaseCommandDto
import com.pharmacy.backend.purchase.service.PurchaseService
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PurchaseFacade(
    private val purchaseService: PurchaseService,
) {
    fun detail(actor: ActorDto, purchaseId: UUID): PurchaseTransactionDto = purchaseService.detail(actor, purchaseId)

    fun create(command: CreatePurchaseCommandDto): PurchaseTransactionDto =
        purchaseService.create(command)

    fun post(command: PostPurchaseCommandDto): PurchaseTransactionDto =
        purchaseService.post(command)

    fun reverse(command: ReversePurchaseCommandDto): PurchaseTransactionDto =
        purchaseService.reverse(command)

    fun list(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<PurchaseTransactionDto> =
        purchaseService.list(actor, query)
}
