package com.pharmacy.backend.payment.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.payment.dto.CreatePaymentCommandDto
import com.pharmacy.backend.payment.dto.PaymentDto
import com.pharmacy.backend.payment.dto.ReversePaymentCommandDto
import com.pharmacy.backend.payment.service.PaymentService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class PaymentFacade(
    private val paymentService: PaymentService,
    private val historyService: com.pharmacy.backend.payment.service.PaymentHistoryService,
) {
    fun history(actor: ActorDto, query: com.pharmacy.backend.payment.dto.PaymentHistoryQueryDto) =
        historyService.list(actor, query)

    fun create(command: CreatePaymentCommandDto): PaymentDto =
        paymentService.create(command)

    fun reverse(command: ReversePaymentCommandDto): PaymentDto =
        paymentService.reverse(command)

    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<PaymentDto> = paymentService.list(actor, accountId, query)
}
