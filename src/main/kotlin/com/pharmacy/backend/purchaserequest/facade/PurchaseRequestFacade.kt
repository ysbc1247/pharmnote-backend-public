package com.pharmacy.backend.purchaserequest.facade

import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.purchaserequest.dto.AdjustPurchaseRequestPriceCommandDto
import com.pharmacy.backend.purchaserequest.dto.ApplySupplierPaymentCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentApplicationResultDto
import com.pharmacy.backend.purchaserequest.dto.CreatePurchaseRequestDraftCommandDto
import com.pharmacy.backend.purchaserequest.dto.CreateSupplierOpeningBalanceCommandDto
import com.pharmacy.backend.purchaserequest.dto.PrintPurchaseStatementCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestActionCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestCatalogProductDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestCatalogSupplierDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.dto.ReturnPurchaseRequestCommandDto
import com.pharmacy.backend.purchaserequest.dto.SavePurchaseRequestDraftCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableAccountDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableLedgerDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableResponsibleUserDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentDto
import com.pharmacy.backend.purchaserequest.dto.ReverseSupplierPaymentCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentReversalResultDto
import com.pharmacy.backend.purchaserequest.service.PurchaseRequestCatalogService
import com.pharmacy.backend.purchaserequest.service.PurchaseRequestCompletionService
import com.pharmacy.backend.purchaserequest.service.PurchaseRequestHistoryService
import com.pharmacy.backend.purchaserequest.service.PurchaseRequestService
import com.pharmacy.backend.purchaserequest.service.PurchaseStatementService
import com.pharmacy.backend.purchaserequest.service.SupplierPayableService
import com.pharmacy.backend.purchaserequest.service.SupplierPaymentApplicationService
import com.pharmacy.backend.purchaserequest.service.SupplierPaymentReversalService
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class PurchaseRequestFacade(
    private val requestService: PurchaseRequestService,
    private val historyService: PurchaseRequestHistoryService,
    private val catalogService: PurchaseRequestCatalogService,
    private val completionService: PurchaseRequestCompletionService,
    private val statementService: PurchaseStatementService,
    private val payableService: SupplierPayableService,
    private val paymentApplicationService: SupplierPaymentApplicationService,
    private val paymentReversalService: SupplierPaymentReversalService,
) {
    fun reverseSupplierPayment(command: ReverseSupplierPaymentCommandDto): SupplierPaymentReversalResultDto =
        paymentReversalService.reverse(command)

    fun applySupplierPayment(command: ApplySupplierPaymentCommandDto): SupplierPaymentApplicationResultDto =
        paymentApplicationService.apply(command)

    fun listSuppliers(actor: ActorDto): List<PurchaseRequestCatalogSupplierDto> =
        catalogService.listSuppliers(actor)

    fun listProducts(
        actor: ActorDto,
        supplierId: UUID,
        search: String?,
    ): List<PurchaseRequestCatalogProductDto> =
        catalogService.listProducts(actor, supplierId, search)

    fun createDraft(command: CreatePurchaseRequestDraftCommandDto): PurchaseRequestDto =
        requestService.createDraft(command)

    fun saveDraft(command: SavePurchaseRequestDraftCommandDto): PurchaseRequestDto =
        requestService.saveDraft(command)

    fun submit(command: PurchaseRequestActionCommandDto): PurchaseRequestDto =
        requestService.submit(command)

    fun withdraw(command: PurchaseRequestActionCommandDto): PurchaseRequestDto =
        requestService.withdraw(command)

    fun reopen(command: PurchaseRequestActionCommandDto): PurchaseRequestDto =
        requestService.reopen(command)

    fun startSupplierReview(command: PurchaseRequestActionCommandDto): PurchaseRequestDto =
        requestService.startSupplierReview(command)

    fun returnRequest(command: ReturnPurchaseRequestCommandDto): PurchaseRequestDto =
        requestService.returnRequest(command)

    fun adjustPrice(command: AdjustPurchaseRequestPriceCommandDto): PurchaseRequestDto =
        requestService.adjustPrice(command)

    fun complete(command: PurchaseRequestActionCommandDto): PurchaseRequestDto =
        completionService.complete(command)

    fun get(actor: ActorDto, requestId: UUID): PurchaseRequestDto =
        requestService.get(actor, requestId)

    fun history(actor: ActorDto, requestId: UUID, from: LocalDate?, to: LocalDate?, cursor: String?, size: Int) =
        historyService.list(actor,requestId,from,to,cursor,size)

    fun list(
        actor: ActorDto,
        statuses: Set<String>,
        page: Int,
        size: Int,
    ): PageResultDto<PurchaseRequestDto> = requestService.list(actor, statuses, page, size)

    fun previewStatement(actor: ActorDto, requestId: UUID): PurchaseStatementDto =
        statementService.preview(actor, requestId)

    fun printStatement(command: PrintPurchaseStatementCommandDto): PurchaseStatementDto =
        statementService.print(command)

    fun listPayables(
        actor: ActorDto,
        page: Int,
        size: Int,
        from: LocalDate? = null,
        to: LocalDate? = null,
    ): PageResultDto<SupplierPayableAccountDto> = payableService.list(actor, page, size, from, to)

    fun listPayableResponsibleUsers(actor: ActorDto): List<SupplierPayableResponsibleUserDto> =
        payableService.listResponsibleUsers(actor)

    fun createOpeningBalance(
        command: CreateSupplierOpeningBalanceCommandDto,
    ): SupplierPayableAccountDto = payableService.createOpeningBalance(command)

    fun listPayableLedger(
        actor: ActorDto,
        payableAccountId: UUID,
        page: Int,
        size: Int,
    ): PageResultDto<SupplierPayableLedgerDto> =
        payableService.ledger(actor, payableAccountId, page, size)

    fun listSupplierPayments(
        actor: ActorDto,
        payableAccountId: UUID,
        page: Int,
        size: Int,
    ): PageResultDto<SupplierPaymentDto> =
        payableService.payments(actor, payableAccountId, page, size)
}
