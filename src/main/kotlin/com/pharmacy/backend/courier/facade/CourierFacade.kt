package com.pharmacy.backend.courier.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.courier.dto.CompleteCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.AdminCourierListQueryDto
import com.pharmacy.backend.courier.dto.CancelCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CourierCompletionDto
import com.pharmacy.backend.courier.dto.CourierRequestDto
import com.pharmacy.backend.courier.dto.CourierStatementDto
import com.pharmacy.backend.courier.dto.CourierUnshippedLineDto
import com.pharmacy.backend.courier.dto.CreateCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.UpdateCourierRequestCommandDto
import com.pharmacy.backend.courier.service.CourierCompletionService
import com.pharmacy.backend.courier.service.CourierRequestService
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.service.CourierTradeStatementService
import java.util.UUID
import java.math.BigDecimal
import org.springframework.stereotype.Component

@Component
class CourierFacade(
    private val catalogService: com.pharmacy.backend.courier.service.CourierCatalogService,
    private val courierRequestService: CourierRequestService,
    private val courierCompletionService: CourierCompletionService,
    private val statementPreviewService: com.pharmacy.backend.purchaserequest.service.CourierStatementPreviewService,
    private val courierTradeStatementService: CourierTradeStatementService,
) {
    fun catalogProducts(actor: ActorDto, supplierId: UUID): List<com.pharmacy.backend.courier.dto.CourierCatalogProductDto> =
        catalogService.listProducts(actor, supplierId)

    fun create(command: CreateCourierRequestCommandDto): CourierRequestDto =
        courierRequestService.create(command)

    fun list(
        actor: ActorDto,
        query: PageQueryDto,
        accountId: UUID? = null,
    ): PageResultDto<CourierRequestDto> =
        courierRequestService.list(actor, query, accountId)

    fun get(actor: ActorDto, requestId: UUID): CourierRequestDto =
        courierRequestService.get(actor, requestId)

    fun listAdminCentral(
        actor: ActorDto,
        query: AdminCourierListQueryDto,
    ): PageResultDto<CourierRequestDto> = courierRequestService.listAdminCentral(actor, query)

    fun adminOverview(actor: ActorDto): com.pharmacy.backend.courier.dto.AdminCourierOverviewDto =
        courierRequestService.adminOverview(actor)

    fun getAdminCentral(actor: ActorDto, requestId: UUID): CourierRequestDto =
        courierRequestService.getAdminCentral(actor, requestId)

    fun update(command: UpdateCourierRequestCommandDto): CourierRequestDto =
        courierRequestService.update(command)

    fun cancel(command: CancelCourierRequestCommandDto): CourierRequestDto =
        courierRequestService.cancel(command)

    fun unshipped(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<CourierUnshippedLineDto> = courierRequestService.unshipped(actor, query)

    fun statement(actor: ActorDto, requestId: UUID): CourierStatementDto =
        courierRequestService.statement(actor, requestId)

    fun previewTradeStatements(actor: ActorDto, requestId: UUID): List<PurchaseStatementDto> =
        statementPreviewService.preview(actor, requestId)

    fun tradeStatements(actor: ActorDto, requestId: UUID): List<PurchaseStatementDto> =
        courierTradeStatementService.list(actor, requestId)

    fun complete(command: CompleteCourierRequestCommandDto): CourierCompletionDto =
        courierCompletionService.complete(command)

    fun startSupplierReview(actor: ActorDto, requestId: UUID): CourierRequestDto =
        courierRequestService.startSupplierReview(actor, requestId)

    fun startCentralReview(actor: ActorDto, requestId: UUID): CourierRequestDto =
        courierRequestService.startCentralReview(actor, requestId)

    fun requestRevision(actor: ActorDto, requestId: UUID, reason: String): CourierRequestDto =
        courierRequestService.requestRevision(actor, requestId, reason)

    fun requestCentralRevision(actor: ActorDto, requestId: UUID, reason: String): CourierRequestDto =
        courierRequestService.requestCentralRevision(actor, requestId, reason)

    fun adjustPurchasePrice(
        actor: ActorDto,
        requestId: UUID,
        detailId: UUID,
        adjustedPrice: BigDecimal,
        reason: String,
        idempotencyKey: String,
    ): CourierRequestDto = courierRequestService.adjustPurchasePrice(
        actor,
        requestId,
        detailId,
        adjustedPrice,
        reason,
        idempotencyKey,
    )
}
