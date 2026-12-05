package com.pharmacy.backend.order.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.order.dto.OrderRequestDto
import com.pharmacy.backend.order.dto.UpdateOrderRequestCommandDto
import com.pharmacy.backend.order.service.OrderRequestService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class OrderRequestFacade(
    private val orderRequestService: OrderRequestService,
) {
    fun overview(actor: ActorDto, query: com.pharmacy.backend.order.dto.OrderOverviewQueryDto) = orderRequestService.overview(actor, query)

    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<OrderRequestDto> =
        orderRequestService.list(actor, accountId, query)

    fun update(command: UpdateOrderRequestCommandDto): OrderRequestDto =
        orderRequestService.update(command)
}
