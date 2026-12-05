package com.pharmacy.backend.sales.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.sales.dto.CreateSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.ReverseSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.SalesTransactionDto
import com.pharmacy.backend.sales.dto.VehicleCourierHistoryDto
import com.pharmacy.backend.sales.service.SalesTransactionService
import com.pharmacy.backend.sales.service.VehicleCourierHistoryService
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.service.CourierTradeStatementService
import java.util.UUID
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import org.springframework.stereotype.Component

@Component
class SalesTransactionFacade(
    private val salesTransactionService: SalesTransactionService,
    private val courierTradeStatementService: CourierTradeStatementService,
    private val vehicleCourierHistoryService: VehicleCourierHistoryService,
) {
    fun create(command: CreateSalesTransactionCommandDto): SalesTransactionDto {
        if (command.salesChannel != SalesTransactionService.VEHICLE_COURIER || command.visitSessionId != null ||
            command.transactionType != SalesTransactionService.VISIT_SALE || command.lines.any { it.lineAction != null && it.lineAction != "sale" }) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return salesTransactionService.create(command)
    }

    fun reverse(command: ReverseSalesTransactionCommandDto): SalesTransactionDto =
        salesTransactionService.reverse(command)

    fun getTradeStatement(actor: ActorDto, transactionId: UUID): PurchaseStatementDto =
        courierTradeStatementService.getSalesStatement(actor, transactionId)

    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<SalesTransactionDto> =
        salesTransactionService.list(actor, accountId, query)

    fun vehicleCourierHistory(actor: ActorDto, query: PageQueryDto, accountId: UUID? = null): PageResultDto<VehicleCourierHistoryDto> =
        vehicleCourierHistoryService.list(actor, query, accountId)
}
