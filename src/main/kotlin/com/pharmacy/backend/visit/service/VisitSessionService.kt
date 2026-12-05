package com.pharmacy.backend.visit.service

import com.pharmacy.backend.common.text.productDisplayName
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.entity.AccountProductMappingEntity
import com.pharmacy.backend.account.repository.AccountProductMappingRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.entity.ProductEntity
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.common.text.koreanWon
import com.pharmacy.backend.common.text.productDisplayName
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.order.entity.OrderRequestEntity
import com.pharmacy.backend.order.repository.OrderRequestRepository
import com.pharmacy.backend.payment.dto.CreatePaymentCommandDto
import com.pharmacy.backend.payment.repository.PaymentRepository
import com.pharmacy.backend.payment.service.PaymentService
import com.pharmacy.backend.sales.dto.CreateSalesTransactionCommandDto
import com.pharmacy.backend.sales.dto.SalesLineCommandDto
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository
import com.pharmacy.backend.sales.service.SalesTransactionService
import com.pharmacy.backend.schedule.repository.VisitScheduleRepository
import com.pharmacy.backend.schedule.service.VisitScheduleService
import com.pharmacy.backend.tenant.repository.TenantRepository
import com.pharmacy.backend.visit.dto.AutosaveVisitLineCommandDto
import com.pharmacy.backend.visit.dto.ConfirmVisitClientCommandDto
import com.pharmacy.backend.visit.dto.FinalizeVisitSessionCommandDto
import com.pharmacy.backend.visit.dto.FinalizeVisitSessionDto
import com.pharmacy.backend.visit.dto.SaveVisitPickingLineCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPreparationLineCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPreparationSnapshotCommandDto
import com.pharmacy.backend.visit.dto.StartVisitSessionCommandDto
import com.pharmacy.backend.visit.dto.VisitSessionDto
import com.pharmacy.backend.visit.dto.VisitHistoryItemDto
import com.pharmacy.backend.visit.dto.VisitHistoryQueryDto
import com.pharmacy.backend.visit.dto.VisitShareMessageDto
import com.pharmacy.backend.visit.dto.VisitSettlementDto
import com.pharmacy.backend.visit.entity.VisitSessionDetailEntity
import com.pharmacy.backend.visit.entity.VisitSessionHeaderEntity
import com.pharmacy.backend.visit.mapper.VisitSessionEntityMapper
import com.pharmacy.backend.visit.mapper.VisitHistoryEntityMapper
import com.pharmacy.backend.visit.repository.VisitSessionDetailRepository
import com.pharmacy.backend.visit.repository.VisitSessionHeaderRepository
import java.math.BigDecimal
import java.math.RoundingMode
import com.pharmacy.backend.visit.dto.VisitLinePriceDto
import com.pharmacy.backend.account.service.RecommendedSalePriceService
import com.pharmacy.backend.account.service.RecommendedSalePriceResolution
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.transaction.annotation.Transactional

@Service
class VisitSessionService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val visitSessionHeaderRepository: VisitSessionHeaderRepository,
    private val visitSessionDetailRepository: VisitSessionDetailRepository,
    private val accountRepository: AccountRepository,
    private val appUserRepository: AppUserRepository,
    private val accountProductMappingRepository: AccountProductMappingRepository,
    private val tenantRepository: TenantRepository,
    private val visitScheduleRepository: VisitScheduleRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val orderRequestRepository: OrderRequestRepository,
    private val salesTransactionHeaderRepository: SalesTransactionHeaderRepository,
    private val salesTransactionDetailRepository: SalesTransactionDetailRepository,
    private val paymentRepository: PaymentRepository,
    private val inventoryService: InventoryService,
    private val salesTransactionService: SalesTransactionService,
    private val paymentService: PaymentService,
    private val visitScheduleService: VisitScheduleService,
    private val visitSessionEntityMapper: VisitSessionEntityMapper,
    private val visitHistoryEntityMapper: VisitHistoryEntityMapper,
    private val visitHistoryFinancialRepository: com.pharmacy.backend.visit.repository.VisitHistoryFinancialRepository,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val privateSignatureStorage: PrivateSignatureStorage,
    private val clock: Clock,
    private val orderExecutionService: com.pharmacy.backend.order.service.OrderExecutionService,
    private val recommendedSalePriceService: RecommendedSalePriceService,
    private val visitLinePriceService: VisitLinePriceService,
    private val linkedSalesReturnService: com.pharmacy.backend.sales.service.LinkedSalesReturnService,
) {

    @Transactional
    fun start(command: StartVisitSessionCommandDto): VisitSessionDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.SALES_REP_ROLE,
        )
        val account = getAuthorizedAccount(command.actor, command.accountId)
        val sessionId = UUID.nameUUIDFromBytes(
            "visit:${command.actor.tenantId}:${command.idempotencyKey}"
                .toByteArray(StandardCharsets.UTF_8),
        )
        visitSessionHeaderRepository.findByTenantIdAndId(
            command.actor.tenantId,
            sessionId,
        )?.let { return toDetailedDto(it) }
        visitSessionHeaderRepository
            .findFirstByTenantIdAndAccountIdAndSalesRepUserIdAndStatusOrderByStartedAtDesc(
                command.actor.tenantId,
                command.accountId,
                command.actor.userId,
                DRAFT,
            )
            ?.let { return toDetailedDto(it) }
        command.visitScheduleId?.let { scheduleId ->
            val schedule = visitScheduleRepository.findForUpdate(
                command.actor.tenantId,
                scheduleId,
            ) ?: throw BusinessException(ErrorCode.VISIT_SCHEDULE_NOT_FOUND)
            if (
                schedule.accountId != account.id ||
                schedule.ownerUserId != command.actor.userId ||
                schedule.status != SCHEDULED
            ) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
        }
        val now = clock.instant()
        val session = VisitSessionHeaderEntity(
            id = sessionId,
            tenantId = command.actor.tenantId,
            accountId = account.id,
            salesRepUserId = command.actor.userId,
            visitScheduleId = command.visitScheduleId,
            status = DRAFT,
            startedAt = now,
            lastSavedAt = now,
            finalizedAt = null,
            vehicleCheckedAt = null,
            preparationConfirmedAt = null,
            clientConfirmedAt = null,
            clientConfirmationMethod = null,
            signatureStorageKey = null,
            signatureSha256 = null,
            restockCompletedAt = null,
            restockCompletedByUserId = null,
            saleAmount = BigDecimal.ZERO,
            returnAmount = BigDecimal.ZERO,
            sampleAmount = BigDecimal.ZERO,
            paymentAmount = BigDecimal.ZERO,
            receivableBalanceAfter = account.currentReceivableBalance,
            finalizationIdempotencyKey = null,
            note = normalize(command.note),
            idempotencyKey = command.idempotencyKey,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            previousReceivableAmount = account.currentReceivableBalance,
            receivableBeforePaymentAmount = account.currentReceivableBalance,
        )
        jpaInsertRepository.insert(session)
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_STARTED, session.id)
        return visitSessionEntityMapper.toDto(session)
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, sessionId: UUID): VisitSessionDto =
        toDetailedDto(getAuthorizedSession(actor, sessionId, lock = false))

    @Transactional(readOnly = true)
    fun inProgress(actor: ActorDto): List<VisitSessionDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        return visitSessionHeaderRepository
            .findAllByTenantIdAndSalesRepUserIdAndStatusOrderByLastSavedAtDesc(
                actor.tenantId,
                actor.userId,
                DRAFT,
            )
            .map(::toDetailedDto)
    }

    @Transactional
    fun abandon(actor: ActorDto, sessionId: UUID): VisitSessionDto {
        val session = getAuthorizedSession(actor, sessionId, lock = true)
        if (session.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val signatureStorageKey = session.signatureStorageKey
        visitSessionDetailRepository.deleteAllInBatch(
            visitSessionDetailRepository.findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(
                actor.tenantId,
                session.id,
            ),
        )
        val now = clock.instant()
        session.status = ABANDONED
        session.cancelledAt = now
        session.vehicleCheckedAt = null
        session.preparationConfirmedAt = null
        session.clientConfirmedAt = null
        session.clientConfirmationMethod = null
        session.signatureStorageKey = null
        session.signatureSha256 = null
        session.saleAmount = BigDecimal.ZERO
        session.returnAmount = BigDecimal.ZERO
        session.sampleAmount = BigDecimal.ZERO
        session.paymentAmount = BigDecimal.ZERO
        session.note = null
        session.updatedByUserId = actor.userId
        session.updatedAt = now
        audit(actor, BusinessAuditAction.VISIT_SESSION_ABANDONED, session.id)
        signatureStorageKey?.let(privateSignatureStorage::delete)
        return visitSessionEntityMapper.toDto(session)
    }

    @Transactional(readOnly = true)
    fun history(query: VisitHistoryQueryDto): PageResultDto<VisitHistoryItemDto> {
        authorizationService.requireAnyRole(
            query.actor,
            AuthorizationService.SALES_REP_ROLE,
        )
        if (
            query.toDate.isBefore(query.fromDate) ||
            ChronoUnit.DAYS.between(query.fromDate, query.toDate) > MAX_HISTORY_RANGE_DAYS
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val tenant = tenantRepository.findByIdAndStatus(query.actor.tenantId, ACTIVE)
            ?: throw BusinessException(ErrorCode.TENANT_NOT_FOUND)
        val zoneId = ZoneId.of(tenant.timezone)
        val fromInstant = query.fromDate.atStartOfDay(zoneId).toInstant()
        val toInstant = query.toDate.plusDays(1).atStartOfDay(zoneId).toInstant()
        val pageRequest = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.DESC, "finalizedAt", "id"),
        )
        val page = query.accountId?.let { accountId ->
            val account = accountRepository.findByTenantIdAndId(query.actor.tenantId, accountId)
                ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
            authorizationService.requireOwnerOrAdmin(query.actor, account.ownerUserId)
            visitSessionHeaderRepository.findFinalizedByAccount(
                query.actor.tenantId,
                accountId,
                fromInstant,
                toInstant,
                pageRequest,
            )
        } ?: visitSessionHeaderRepository.findFinalizedBySalesRepresentative(
            query.actor.tenantId,
            query.actor.userId,
            fromInstant,
            toInstant,
            pageRequest,
        )
        if (page.isEmpty) {
            return PageResultDto(emptyList(), page.number, page.size, 0, page.totalPages)
        }

        val sessions = page.content
        val details = visitSessionDetailRepository
            .findAllByTenantIdAndVisitSessionIdInOrderByVisitSessionIdAscCreatedAtAsc(
                query.actor.tenantId,
                sessions.map(VisitSessionHeaderEntity::id),
            )
            .filter { it.saleQuantity > 0 || it.backorderQuantity > 0 }
        val variants = details.map(VisitSessionDetailEntity::productVariantId)
            .distinct()
            .chunked(BATCH_SIZE)
            .flatMap { ids -> productVariantRepository.findAllByTenantIdAndIdIn(query.actor.tenantId, ids) }
            .associateBy { it.id }
        val products = variants.values.map { it.productId }
            .distinct()
            .chunked(BATCH_SIZE)
            .flatMap { ids -> productRepository.findAllByTenantIdAndIdIn(query.actor.tenantId, ids) }
            .associateBy { it.id }
        val accounts = sessions.map(VisitSessionHeaderEntity::accountId)
            .distinct()
            .chunked(BATCH_SIZE)
            .flatMap { ids -> accountRepository.findAllByTenantIdAndIdIn(query.actor.tenantId, ids) }
            .associateBy { it.id }
        val financialStates = visitHistoryFinancialRepository.states(query.actor.tenantId, sessions.map { it.id })
        val detailsBySession = details.groupBy(VisitSessionDetailEntity::visitSessionId)
        val items = sessions.map { session ->
            val account = accounts[session.accountId]
                ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
            val lines = detailsBySession[session.id].orEmpty().map { detail ->
                val variant = variants[detail.productVariantId]
                    ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
                val product = products[variant.productId]
                    ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
                visitHistoryEntityMapper.toHistoryLineDto(detail).copy(
                    productName = product.productNameAbbr?.trim()?.takeIf(String::isNotBlank)
                        ?: product.name,
                    variantName = variant.variantName?.trim()?.takeIf(String::isNotBlank)
                        ?: variant.displayName,
                )
            }
            visitHistoryEntityMapper.toHistoryItemDto(session).copy(
                accountName = account.name,
                itemCount = lines.size,
                lines = lines,
                financialState = financialStates[session.id]?.let { state ->
                    var result = state
                    if ((session.saleAmount.signum() != 0 || session.returnAmount.signum() != 0) &&
                        state.transactions.none { it.originalTransactionId == null && it.transactionType != "sample" })
                        result = result.copy(salesStatus = "unknown", effectiveNetSalesAmount = null, cancellationAmountDelta = null)
                    if (session.paymentAmount.signum() != 0 && state.payments.none { it.originalPaymentId == null })
                        result = result.copy(paymentStatus = "unknown", originalPaymentAmount = null, effectivePaymentAmount = null)
                    result
                },
            )
        }
        return PageResultDto(
            items = items,
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional
    fun confirmVehicleInventory(actor: ActorDto, sessionId: UUID): VisitSessionDto {
        val session = getAuthorizedSession(actor, sessionId, lock = true)
        if (session.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        if (session.vehicleCheckedAt == null) {
            val now = clock.instant()
            val vehicle = inventoryService.getVehicleLocation(actor)
            val details = visitSessionDetailRepository
                .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(actor.tenantId, session.id)
            requireActiveEntryVariants(actor, details.filter { it.lineType != RETURN_LINE && it.requestedQuantity > 0 }.map { it.productVariantId })
            details.filter { it.lineType == SALE_LINE }.forEach { line ->
                val available = inventoryService.getAvailableQuantity(
                    actor.tenantId,
                    vehicle.id,
                    line.productVariantId,
                )
                if (line.securedQuantity > available.coerceAtLeast(0)) {
                    throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                }
                line.vehicleAvailableSnapshot = available
                line.saleQuantity = line.securedQuantity
                line.backorderQuantity = line.requestedQuantity - line.securedQuantity
                line.updatedAt = now
            }
            session.vehicleCheckedAt = now
            session.lastSavedAt = now
            session.updatedAt = now
            audit(actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        }
        return toPersistedDetailedDto(session)
    }

    @Transactional
    fun confirmClient(command: ConfirmVisitClientCommandDto): VisitSessionDto {
        val session = getAuthorizedSession(command.actor, command.sessionId, lock = true)
        if (session.status !in setOf(DRAFT, FINALIZED)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        if (session.status == DRAFT) {
            val details = visitSessionDetailRepository
                .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(command.actor.tenantId, session.id)
            if (!hasCompletedVehicleCheck(session, details)) {
                throw BusinessException(ErrorCode.VISIT_VEHICLE_CHECK_REQUIRED)
            }
            if (details.any { it.requestedQuantity > 0 && it.lineType != SAMPLE_LINE && visitLinePriceService.frozen(it) == null }) {
                throw BusinessException(ErrorCode.VISIT_PRICE_SNAPSHOT_REQUIRED)
            }
        }
        if (session.status == DRAFT && session.clientConfirmedAt == null) {
            val details = visitSessionDetailRepository.findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(command.actor.tenantId, session.id)
            requireActiveEntryVariants(command.actor, details.filter { it.lineType != RETURN_LINE && it.requestedQuantity > 0 }.map { it.productVariantId })
        }
        val sha256 = command.signatureSha256.lowercase()
        val storageKey = privateSignatureStorage.store(
            tenantId = command.actor.tenantId,
            visitSessionId = session.id,
            signatureData = command.signatureData,
            expectedSha256 = sha256,
        )
        if (session.clientConfirmedAt != null) {
            if (
                session.signatureStorageKey != storageKey ||
                session.signatureSha256 != sha256
            ) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toPersistedDetailedDto(session)
        }
        val now = clock.instant()
        session.clientConfirmedAt = now
        session.clientConfirmationMethod = SIGNATURE
        session.signatureStorageKey = storageKey
        session.signatureSha256 = sha256
        session.lastSavedAt = now
        session.updatedAt = now
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        return toPersistedDetailedDto(session)
    }

    @Transactional(readOnly = true)
    fun clientSignature(actor: ActorDto, sessionId: UUID): ByteArray {
        val session = getAuthorizedSession(actor, sessionId, lock = false)
        val storageKey = session.signatureStorageKey
            ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        return privateSignatureStorage.read(storageKey)
    }

    @Transactional
    fun completeRestock(actor: ActorDto, sessionId: UUID): VisitSessionDto {
        val session = getAuthorizedSession(actor, sessionId, lock = true)
        if (session.status != FINALIZED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        if (session.restockCompletedAt == null) {
            val now = clock.instant()
            session.restockCompletedAt = now
            session.restockCompletedByUserId = actor.userId
            session.updatedAt = now
            audit(actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        }
        return toPersistedDetailedDto(session)
    }

    @Transactional(readOnly = true)
    fun settlement(actor: ActorDto, sessionId: UUID): VisitSettlementDto {
        val session = getAuthorizedSession(actor, sessionId, lock = false)
        val details = visitSessionDetailRepository
            .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(actor.tenantId, session.id)
        val originals = if (session.status == FINALIZED) emptyMap() else linkedSalesReturnService.originals(actor.tenantId, session.accountId,
            details.filter { it.saleQuantity > 0 }.mapNotNull { line -> line.originalSalesTransactionDetailId?.let {
                com.pharmacy.backend.sales.service.LinkedReturnRequest(it, line.productVariantId, line.saleQuantity)
            } }, lock = false)
        val saleAmount = if (session.status == FINALIZED) session.saleAmount else lineAmount(details, SALE_LINE)
        val returnAmount = if (session.status == FINALIZED) session.returnAmount else details.filter { it.lineType == RETURN_LINE }.fold(BigDecimal.ZERO) { sum, line ->
            val amount = line.originalSalesTransactionDetailId?.takeIf { line.saleQuantity > 0 }?.let {
                linkedSalesReturnService.snapshot(originals.getValue(it), line.id, session.id, line.saleQuantity,
                    line.returnReasonCode, clock.instant()).amount.abs()
            } ?: (line.saleUnitPrice ?: BigDecimal.ZERO).multiply(line.saleQuantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP)
            sum.add(amount)
        }
        val sampleAmount = BigDecimal.ZERO
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, session.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        val netSalesAmount = saleAmount.subtract(returnAmount)
        val recentPayment = if (account.defaultPaymentAmount == null) {
            paymentRepository.findRecentValidReceipts(actor.tenantId, account.id, PageRequest.of(0, 1)).firstOrNull()
        } else null
        val suggestionSource = when {
            account.defaultPaymentAmount != null -> "account_default"
            recentPayment != null -> "recent_payment"
            else -> "current_sale"
        }
        val baseAmount = account.defaultPaymentAmount ?: recentPayment?.amount ?: netSalesAmount
        val receivableBeforePayment = account.currentReceivableBalance.add(netSalesAmount).max(BigDecimal.ZERO)
        val suggestedPaymentAmount = baseAmount.max(BigDecimal.ZERO).min(receivableBeforePayment)
        return VisitSettlementDto(
            visitSessionId = session.id,
            saleAmount = saleAmount,
            returnAmount = returnAmount,
            sampleAmount = sampleAmount,
            netSalesAmount = netSalesAmount,
            currentReceivableBalance = account.currentReceivableBalance,
            suggestedPaymentAmount = suggestedPaymentAmount,
            paymentSuggestionSource = suggestionSource,
            paymentSuggestionBaseAmount = baseAmount,
            paymentSuggestionCapped = baseAmount > suggestedPaymentAmount,
        )
    }

    @Transactional(readOnly = true)
    fun shareMessage(actor: ActorDto, sessionId: UUID): VisitShareMessageDto {
        val session = getAuthorizedSession(actor, sessionId, lock = false)
        if (session.status != FINALIZED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, session.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        val tenant = tenantRepository.findByIdAndStatus(actor.tenantId, ACTIVE)
            ?: throw BusinessException(ErrorCode.TENANT_NOT_FOUND)
        val salesRep = appUserRepository.findByTenantIdAndId(actor.tenantId, session.salesRepUserId)
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val details = visitSessionDetailRepository
            .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(actor.tenantId, session.id)
        val variants = productVariantRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            details.map(VisitSessionDetailEntity::productVariantId).distinct(),
        ).associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            variants.values.map { it.productId }.distinct(),
        ).associateBy { it.id }
        val transactionIds = salesTransactionHeaderRepository
            .findAllByTenantIdAndVisitSessionIdOrderByTransactionAt(actor.tenantId, session.id)
            .filter { it.originalTransactionId == null }
            .map { it.id }
        val postedLines = if (transactionIds.isEmpty()) emptyMap() else salesTransactionDetailRepository
            .findAllByTenantIdAndSalesTransactionIdInOrderBySalesTransactionIdAscCreatedAtAsc(actor.tenantId, transactionIds)
            .filter { it.sourceVisitSessionDetailId != null }
            .groupBy { it.sourceVisitSessionDetailId!! }
        val itemLines = details
            .filter { it.saleQuantity > 0 || it.backorderQuantity > 0 }
            .map { detail ->
                val variant = variants[detail.productVariantId]
                val productName = variant?.let { products[it.productId]?.name }
                val name = productDisplayName(productName, variant?.displayName, separator = " · ")
                val lineType = when (detail.lineType) {
                    SALE_LINE -> "판매"
                    RETURN_LINE -> "반품"
                    SAMPLE_LINE -> "샘플"
                    else -> detail.lineType
                }
                buildString {
                    append("- ").append(name).append(" (").append(lineType).append(") ")
                    append(formatQuantity(detail.saleQuantity)).append("개")
                    if (detail.lineType != SAMPLE_LINE) {
                        val snapshots = postedLines[detail.id]
                        val unitPrice = snapshots?.firstOrNull()?.unitPriceSnapshot ?: detail.saleUnitPrice ?: BigDecimal.ZERO
                        val lineAmount = snapshots?.fold(BigDecimal.ZERO) { amount, line -> amount.add(line.amount) }?.abs()
                            ?: unitPrice.multiply(detail.saleQuantity.toBigDecimal())
                        append(" × ").append(koreanWon(unitPrice, unitPrice = true))
                        append(" = ").append(formatWon(lineAmount))
                    }
                    if (detail.backorderQuantity > 0) {
                        append(", 미출고 ").append(formatQuantity(detail.backorderQuantity)).append("개")
                    }
                }
            }
            .joinToString("\n")
            .ifBlank { "- 거래 품목 없음" }
        val template = account.shareMessageTemplate
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: tenant.defaultShareMessageTemplate
        val completeTemplate = if (template.contains("{items}")) {
            template
        } else {
            "$template\n\n거래 품목\n{items}"
        }
        val values = mapOf(
            "{account_name}" to account.name,
            "{items}" to itemLines,
            "{sales_total}" to formatWon(session.saleAmount.subtract(session.returnAmount)),
            "{payment_amount}" to formatWon(session.paymentAmount),
            "{receivable_balance}" to formatWon(session.receivableBalanceAfter ?: BigDecimal.ZERO),
        )
        val rendered = values.entries.fold(completeTemplate) { message, (placeholder, value) ->
            message.replace(placeholder, value)
        }
        val summary = "이번 거래금액: ${values.getValue("{sales_total}")}\n" +
            "수금액: ${values.getValue("{payment_amount}")}\n" +
            "수금 후 잔액: ${values.getValue("{receivable_balance}")}"
        return VisitShareMessageDto(
            visitSessionId = session.id,
            message = (salesRep.businessName?.takeIf(String::isNotBlank)?.let { "회사명: $it\n" } ?: "") +
                "영업담당자: ${salesRep.displayName}\n\n$rendered\n\n$summary",
        )
    }

    @Transactional
    fun autosaveLine(command: AutosaveVisitLineCommandDto): VisitSessionDto {
        val session = getAuthorizedSession(command.actor, command.sessionId, lock = true)
        val canonicalLineType = canonicalVisitLineType(command.lineType)
        if (
            session.status != DRAFT ||
            canonicalLineType !in LINE_TYPES ||
            command.requestedQuantity < 0 ||
            command.recommendedUnitPrice?.let { it < BigDecimal.ZERO } == true ||
            command.saleUnitPrice?.let { it < BigDecimal.ZERO } == true ||
            (canonicalLineType == SAMPLE_LINE &&
                (command.saleUnitPrice ?: BigDecimal.ZERO)
                    .compareTo(BigDecimal.ZERO) != 0)
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val variant = productVariantRepository.findAllForEntryUpdate(
            command.actor.tenantId,
            listOf(command.productVariantId),
        ).singleOrNull() ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        val vehicle = inventoryService.getVehicleLocation(command.actor)
        val available = if (canonicalLineType == RETURN_LINE) {
            0
        } else {
            inventoryService.getAvailableQuantity(
                command.actor.tenantId,
                vehicle.id,
                command.productVariantId,
            )
        }
        val fulfilledQuantity = when (canonicalLineType) {
            RETURN_LINE -> command.requestedQuantity
            else -> minOf(command.requestedQuantity, available.coerceAtLeast(0))
        }
        val calculatedBackorderQuantity = if (canonicalLineType == SALE_LINE) {
            command.requestedQuantity - fulfilledQuantity
        } else {
            0
        }
        val now = clock.instant()
        val existingLine = visitSessionDetailRepository
            .findByTenantIdAndVisitSessionIdAndProductVariantIdAndLineType(
                command.actor.tenantId,
                session.id,
                command.productVariantId,
                canonicalLineType,
            )
        if (command.requestedQuantity == 0) {
            existingLine?.let(visitSessionDetailRepository::delete)
            if (existingLine != null && (canonicalLineType == SALE_LINE || session.clientConfirmedAt != null)) clearClientConfirmation(session)
            session.lastSavedAt = now
            session.updatedAt = now
            audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
            return toPersistedDetailedDto(session)
        }
        val sourceOrder = command.sourceOrderRequestId ?: existingLine?.sourceOrderRequestId
        if (sourceOrder != null) {
            if (canonicalLineType != SALE_LINE || (existingLine?.sourceOrderRequestId != null && existingLine.sourceOrderRequestId != sourceOrder)) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            orderExecutionService.validateVisit(command.actor, sourceOrder, session.accountId, command.productVariantId, command.requestedQuantity)
        }
        val explicitReturn = command.originalSalesTransactionDetailId != null || command.returnReasonCode != null || command.unlinkedReturnReason != null
        val originalId = if (explicitReturn) command.originalSalesTransactionDetailId else existingLine?.originalSalesTransactionDetailId
        val reason = normalize(if (explicitReturn) command.returnReasonCode else existingLine?.returnReasonCode)
        val unlinkedReason = normalize(if (explicitReturn) command.unlinkedReturnReason else existingLine?.unlinkedReturnReason)
        val original = originalId?.takeIf { command.requestedQuantity > 0 }?.let {
            if (canonicalLineType != RETURN_LINE) throw BusinessException(ErrorCode.VALIDATION_FAILED)
            linkedSalesReturnService.originals(command.actor.tenantId, session.accountId,
                listOf(com.pharmacy.backend.sales.service.LinkedReturnRequest(it, command.productVariantId, command.requestedQuantity)), false).getValue(it)
        }
        if (canonicalLineType == RETURN_LINE && command.requestedQuantity > 0 &&
            (reason.isNullOrBlank() || (original == null && unlinkedReason.isNullOrBlank()))) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val price = resolveLegacyPrice(command.actor, session.accountId, variant.productId, canonicalLineType,
            existingLine, original, command.saleUnitPrice, command.priceChangeReason, command.requestedQuantity)
        val actualPrice = price.actualPrice
        val normalizedNote = normalize(command.note)
        val changed = existingLine == null ||
            existingLine.sourceOrderRequestId != sourceOrder ||
            existingLine.requestedQuantity != command.requestedQuantity ||
            existingLine.saleQuantity != fulfilledQuantity ||
            existingLine.backorderQuantity != calculatedBackorderQuantity ||
            visitLinePriceService.frozen(existingLine) != price.frozen ||
            existingLine.priceChangeReason != price.overrideReason ||
            existingLine.saleUnitPrice != actualPrice ||
            existingLine.originalSalesTransactionDetailId != originalId || existingLine.returnReasonCode != reason ||
            existingLine.unlinkedReturnReason != unlinkedReason ||
            existingLine.note != normalizedNote
        if (changed && canonicalLineType != RETURN_LINE && !variant.active) {
            throw BusinessException(ErrorCode.VISIT_VARIANT_INACTIVE)
        }
        if (changed && session.clientConfirmedAt != null) {
            clearClientConfirmation(session)
        }
        val line = existingLine
            ?.apply {
                sourceOrderRequestId = sourceOrder
                requestedQuantity = command.requestedQuantity
                vehicleAvailableSnapshot = available
                securedQuantity = fulfilledQuantity
                saleQuantity = fulfilledQuantity
                backorderQuantity = calculatedBackorderQuantity
                visitLinePriceService.apply(command.actor, this, price)
                note = normalizedNote
                originalSalesTransactionDetailId = originalId
                returnReasonCode = reason
                unlinkedReturnReason = unlinkedReason
                updatedAt = now
            }
            ?: VisitSessionDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                visitSessionId = session.id,
                productVariantId = command.productVariantId,
                lineType = canonicalLineType,
                requestedQuantity = command.requestedQuantity,
                vehicleAvailableSnapshot = available,
                securedQuantity = fulfilledQuantity,
                saleQuantity = fulfilledQuantity,
                backorderQuantity = calculatedBackorderQuantity,
                recommendedUnitPrice = price.frozen?.recommendedPrice,
                saleUnitPrice = actualPrice,
                priceChangeReason = null,
                note = normalizedNote,
                createdAt = now,
                updatedAt = now,
                entityVersion = 0,
                sourceOrderRequestId = sourceOrder,
                originalSalesTransactionDetailId = originalId,
                returnReasonCode = reason,
                unlinkedReturnReason = unlinkedReason,
            ).also { visitLinePriceService.apply(command.actor, it, price, newLine = true) }
                .also(jpaInsertRepository::insert)
        session.lastSavedAt = now
        session.updatedAt = now
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        return toPersistedDetailedDto(session)
    }

    @Transactional
    fun savePreparationLine(command: SaveVisitPreparationLineCommandDto): VisitSessionDto {
        val session = getAuthorizedSession(command.actor, command.sessionId, lock = true)
        val canonicalLineType = canonicalVisitLineType(command.lineType)
        if (
            session.status != DRAFT ||
            session.clientConfirmedAt != null ||
            canonicalLineType !in setOf(SALE_LINE, RETURN_LINE) ||
            command.requestedQuantity < 0 ||
            command.recommendedUnitPrice?.let { it < BigDecimal.ZERO } == true ||
            command.saleUnitPrice?.let { it < BigDecimal.ZERO } == true
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val variant = productVariantRepository.findAllForEntryUpdate(
            command.actor.tenantId,
            listOf(command.productVariantId),
        ).singleOrNull() ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        if (command.requestedQuantity > 0 && canonicalLineType != RETURN_LINE && !variant.active) {
            throw BusinessException(ErrorCode.VISIT_VARIANT_INACTIVE)
        }
        val original = command.originalSalesTransactionDetailId?.takeIf { command.requestedQuantity > 0 }?.let {
            if (canonicalLineType != RETURN_LINE) throw BusinessException(ErrorCode.VALIDATION_FAILED)
            linkedSalesReturnService.originals(command.actor.tenantId, session.accountId,
                listOf(com.pharmacy.backend.sales.service.LinkedReturnRequest(it, command.productVariantId, command.requestedQuantity)), false).getValue(it)
        }
        if (canonicalLineType == RETURN_LINE && command.requestedQuantity > 0 &&
            (command.returnReasonCode.isNullOrBlank() || (original == null && command.unlinkedReturnReason.isNullOrBlank()))) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val existingLine = visitSessionDetailRepository
            .findByTenantIdAndVisitSessionIdAndProductVariantIdAndLineType(
                command.actor.tenantId,
                session.id,
                command.productVariantId,
                canonicalLineType,
            )
        val sourceOrder = command.sourceOrderRequestId ?: existingLine?.sourceOrderRequestId
        if (sourceOrder != null) {
            if (canonicalLineType != SALE_LINE || (existingLine?.sourceOrderRequestId != null && existingLine.sourceOrderRequestId != sourceOrder)) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            orderExecutionService.validateVisit(command.actor, sourceOrder, session.accountId, command.productVariantId, command.requestedQuantity)
        }
        val now = clock.instant()
        if (command.requestedQuantity == 0) {
            existingLine?.let(visitSessionDetailRepository::delete)
        } else {
            val price = resolveLegacyPrice(command.actor, session.accountId, variant.productId, canonicalLineType,
                existingLine, original, command.saleUnitPrice, command.priceChangeReason, command.requestedQuantity)
            val returnQuantity = if (canonicalLineType == RETURN_LINE) {
                command.requestedQuantity
            } else {
                0
            }
            existingLine
                ?.apply {
                    sourceOrderRequestId = sourceOrder
                requestedQuantity = command.requestedQuantity
                    vehicleAvailableSnapshot = 0
                    securedQuantity = returnQuantity
                    saleQuantity = returnQuantity
                    backorderQuantity = 0
                    visitLinePriceService.apply(command.actor, this, price)
                    originalSalesTransactionDetailId = command.originalSalesTransactionDetailId
                    returnReasonCode = normalize(command.returnReasonCode)
                    unlinkedReturnReason = normalize(command.unlinkedReturnReason)
                    note = normalize(command.note)
                    updatedAt = now
                }
                ?: VisitSessionDetailEntity(
                    id = UUID.randomUUID(),
                    tenantId = command.actor.tenantId,
                    visitSessionId = session.id,
                    productVariantId = command.productVariantId,
                    lineType = canonicalLineType,
                    requestedQuantity = command.requestedQuantity,
                    vehicleAvailableSnapshot = 0,
                    securedQuantity = returnQuantity,
                    saleQuantity = returnQuantity,
                    backorderQuantity = 0,
                    recommendedUnitPrice = price.frozen?.recommendedPrice,
                    saleUnitPrice = price.actualPrice,
                    priceChangeReason = null,
                    note = normalize(command.note),
                    createdAt = now,
                    updatedAt = now,
                    entityVersion = 0,
                sourceOrderRequestId = sourceOrder,
                    originalSalesTransactionDetailId = command.originalSalesTransactionDetailId,
                    returnReasonCode = normalize(command.returnReasonCode),
                    unlinkedReturnReason = normalize(command.unlinkedReturnReason),
                ).also { visitLinePriceService.apply(command.actor, it, price, newLine = true) }
                    .also(jpaInsertRepository::insert)
        }
        session.lastSavedAt = now
        session.updatedAt = now
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        return toPersistedDetailedDto(session)
    }

    @Transactional
    fun savePreparationSnapshot(
        command: SaveVisitPreparationSnapshotCommandDto,
    ): VisitSessionDto {
        val session = getAuthorizedSession(command.actor, command.sessionId, lock = true)
        val normalizedLines = command.lines.map { line ->
            if (line.lineType == API_SALE_LINE) line.copy(lineType = SALE_LINE) else line
        }
        if (
            session.status != DRAFT ||
            command.expectedVersion < 0 ||
            normalizedLines.size > MAX_PREPARATION_LINES ||
            normalizedLines.any {
                it.lineType !in PREPARATION_LINE_TYPES ||
                    it.requestedQuantity < 0 ||
                    it.saleUnitPrice < BigDecimal.ZERO
            } ||
            normalizedLines.map { it.productVariantId to it.lineType }.distinct().size !=
            normalizedLines.size
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }

        val requestedLines = normalizedLines.filter { it.requestedQuantity > 0 }
        if (command.confirmPreparation && requestedLines.isEmpty()) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val variantIds = normalizedLines.map { it.productVariantId }.distinct()
        val variants = productVariantRepository.findAllForEntryUpdate(
            command.actor.tenantId,
            variantIds,
        ).associateBy { it.id }
        if (variants.size != variantIds.size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val productIds = variants.values.map { it.productId }.distinct()
        val products = productRepository.findAllByTenantIdAndIdIn(
            command.actor.tenantId,
            productIds,
        )
        if (products.size != productIds.size) {
            throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        }

        val currentDetails = visitSessionDetailRepository
            .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(
                command.actor.tenantId,
                session.id,
            )
        val currentByKey = currentDetails.associateBy { it.productVariantId to it.lineType }
        val accountMappings = productIds.chunked(BATCH_SIZE).flatMap {
            accountProductMappingRepository.findAllByTenantIdAndAccountIdAndProductIdIn(command.actor.tenantId, session.accountId, it)
        }.associateBy { it.productId }
        fun recommendations(lineType: String): Map<UUID, RecommendedSalePriceResolution> {
            val needed = requestedLines.filter { it.lineType == lineType && it.originalSalesTransactionDetailId == null &&
                currentByKey[it.productVariantId to it.lineType]?.let(visitLinePriceService::frozen) == null }
                .map { variants.getValue(it.productVariantId).productId }.distinct()
            return recommendedSalePriceService.resolve(command.actor.tenantId, session.accountId, needed,
                includeAccountMapping = lineType == SALE_LINE)
        }
        val saleRecommendations = recommendations(SALE_LINE)
        val returnRecommendations = recommendations(RETURN_LINE)
        val originals = linkedSalesReturnService.originals(command.actor.tenantId, session.accountId,
            requestedLines.mapNotNull { line -> line.originalSalesTransactionDetailId?.let {
                com.pharmacy.backend.sales.service.LinkedReturnRequest(it, line.productVariantId, line.requestedQuantity)
            } }, false)
        requestedLines.forEach { line ->
            if ((line.lineType != RETURN_LINE && line.originalSalesTransactionDetailId != null) ||
                (line.lineType == RETURN_LINE && (line.returnReasonCode.isNullOrBlank() ||
                    (line.originalSalesTransactionDetailId == null && line.unlinkedReturnReason.isNullOrBlank())))) {
                throw BusinessException(ErrorCode.VALIDATION_FAILED)
            }
        }
        requestedLines.sortedBy { it.sourceOrderRequestId }.forEach { line ->
            val existing = currentByKey[line.productVariantId to line.lineType]
            val source = line.sourceOrderRequestId ?: existing?.sourceOrderRequestId
            if (source != null) {
                if (line.lineType != SALE_LINE || (existing?.sourceOrderRequestId != null && existing.sourceOrderRequestId != source)) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                orderExecutionService.validateVisit(command.actor, source, session.accountId, line.productVariantId, line.requestedQuantity)
            }
        }
        val canonicalLines = requestedLines.map { requested ->
            val variant = variants.getValue(requested.productVariantId)
            val price = visitLinePriceService.resolve(command.actor, requested.lineType,
                currentByKey[requested.productVariantId to requested.lineType],
                (if (requested.lineType == SALE_LINE) saleRecommendations else returnRecommendations)[variant.productId],
                requested.originalSalesTransactionDetailId?.let(originals::getValue),
                requested.saleUnitPrice, requested.priceChangeReason, requested.requestedQuantity)
            CanonicalPreparationLine(
                productVariantId = requested.productVariantId,
                productId = variant.productId,
                sourceOrderRequestId = requested.sourceOrderRequestId ?: currentByKey[requested.productVariantId to requested.lineType]?.sourceOrderRequestId,
                lineType = requested.lineType,
                requestedQuantity = requested.requestedQuantity,
                recommendedUnitPrice = price.frozen!!.recommendedPrice,
                saleUnitPrice = price.actualPrice,
                priceChangeReason = price.overrideReason,
                price = price,
                note = normalize(requested.note),
                originalSalesTransactionDetailId = requested.originalSalesTransactionDetailId,
                returnReasonCode = normalize(requested.returnReasonCode),
                unlinkedReturnReason = normalize(requested.unlinkedReturnReason),
            )
        }
        val snapshotMatches = preparationMatches(currentDetails, canonicalLines)
        if (session.entityVersion != command.expectedVersion) {
            if (snapshotMatches && (!command.confirmPreparation || session.preparationConfirmedAt != null)) {
                return toPersistedDetailedDto(session)
            }
            throw BusinessException(ErrorCode.VISIT_DRAFT_VERSION_CONFLICT)
        }

        if ((!snapshotMatches || (command.confirmPreparation && session.preparationConfirmedAt == null)) &&
            requestedLines.any { it.lineType != RETURN_LINE && !variants.getValue(it.productVariantId).active }) {
            throw BusinessException(ErrorCode.VISIT_VARIANT_INACTIVE)
        }
        val now = clock.instant()
        propagateAccountProducts(
            actor = command.actor,
            accountId = session.accountId,
            productIds = canonicalLines
                .filter { it.lineType == SALE_LINE }
                .map { it.productId }
                .toSet(),
            existingMappings = accountMappings,
            now = now,
        )
        if (snapshotMatches) {
            if (command.confirmPreparation && session.preparationConfirmedAt == null) {
                session.preparationConfirmedAt = now
                session.lastSavedAt = now
                session.updatedAt = now
                audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
                visitSessionHeaderRepository.flush()
            }
            return toPersistedDetailedDto(session)
        }

        val canonicalByKey = canonicalLines.associateBy {
            it.productVariantId to it.lineType
        }
        val obsoleteLines = currentDetails.filter { detail ->
            detail.lineType in PREPARATION_LINE_TYPES &&
                (detail.productVariantId to detail.lineType) !in canonicalByKey
        }.toMutableList()
        if (session.vehicleCheckedAt != null || session.clientConfirmedAt != null) {
            obsoleteLines += currentDetails.filter { it.lineType == SAMPLE_LINE }
            session.vehicleCheckedAt = null
            session.clientConfirmedAt = null
            session.clientConfirmationMethod = null
            session.signatureStorageKey = null
            session.signatureSha256 = null
        }
        if (obsoleteLines.isNotEmpty()) {
            visitSessionDetailRepository.deleteAllInBatch(obsoleteLines.distinctBy { it.id })
        }

        canonicalLines.forEach { canonical ->
            val returnQuantity = if (canonical.lineType == RETURN_LINE) {
                canonical.requestedQuantity
            } else {
                0
            }
            currentByKey[canonical.productVariantId to canonical.lineType]
                ?.apply {
                    sourceOrderRequestId = canonical.sourceOrderRequestId
                    requestedQuantity = canonical.requestedQuantity
                    vehicleAvailableSnapshot = 0
                    securedQuantity = returnQuantity
                    saleQuantity = returnQuantity
                    backorderQuantity = 0
                    visitLinePriceService.apply(command.actor, this, canonical.price)
                    originalSalesTransactionDetailId = canonical.originalSalesTransactionDetailId
                    returnReasonCode = canonical.returnReasonCode
                    unlinkedReturnReason = canonical.unlinkedReturnReason
                    note = canonical.note
                    updatedAt = now
                }
                ?: VisitSessionDetailEntity(
                    id = UUID.randomUUID(),
                    tenantId = command.actor.tenantId,
                    visitSessionId = session.id,
                    productVariantId = canonical.productVariantId,
                    lineType = canonical.lineType,
                    requestedQuantity = canonical.requestedQuantity,
                    vehicleAvailableSnapshot = 0,
                    securedQuantity = returnQuantity,
                    saleQuantity = returnQuantity,
                    backorderQuantity = 0,
                    recommendedUnitPrice = canonical.recommendedUnitPrice,
                    saleUnitPrice = canonical.saleUnitPrice,
                    priceChangeReason = canonical.priceChangeReason,
                    sourceOrderRequestId = canonical.sourceOrderRequestId,
                    note = canonical.note,
                    createdAt = now,
                    updatedAt = now,
                    entityVersion = 0,
                    originalSalesTransactionDetailId = canonical.originalSalesTransactionDetailId,
                    returnReasonCode = canonical.returnReasonCode,
                    unlinkedReturnReason = canonical.unlinkedReturnReason,
                ).also { visitLinePriceService.apply(command.actor, it, canonical.price, newLine = true) }
                    .also(jpaInsertRepository::insert)
        }
        session.preparationConfirmedAt = now.takeIf { command.confirmPreparation }
        session.lastSavedAt = now
        session.updatedAt = now
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        visitSessionHeaderRepository.flush()
        return toPersistedDetailedDto(session)
    }

    @Transactional
    fun savePickingLine(command: SaveVisitPickingLineCommandDto): VisitSessionDto {
        val session = getAuthorizedSession(command.actor, command.sessionId, lock = true)
        if (
            session.status != DRAFT ||
            command.securedQuantity < 0
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val line = visitSessionDetailRepository
            .findByTenantIdAndVisitSessionIdAndProductVariantIdAndLineType(
                command.actor.tenantId,
                session.id,
                command.productVariantId,
                SALE_LINE,
            ) ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        if (session.clientConfirmedAt != null && command.securedQuantity == line.securedQuantity) {
            return toPersistedDetailedDto(session)
        }
        if (command.securedQuantity > 0) requireActiveEntryVariants(command.actor, listOf(command.productVariantId))
        val vehicle = inventoryService.getVehicleLocation(command.actor)
        val available = inventoryService.getAvailableQuantity(
            command.actor.tenantId,
            vehicle.id,
            command.productVariantId,
        )
        if (command.securedQuantity > line.requestedQuantity || command.securedQuantity > available.coerceAtLeast(0)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        if (session.clientConfirmedAt != null) {
            clearClientConfirmation(session)
        }
        line.vehicleAvailableSnapshot = available
        line.securedQuantity = command.securedQuantity
        line.saleQuantity = command.securedQuantity
        line.backorderQuantity = line.requestedQuantity - command.securedQuantity
        line.updatedAt = now
        session.lastSavedAt = now
        session.updatedAt = now
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_SAVED, session.id)
        return toPersistedDetailedDto(session)
    }

    @Transactional
    fun finalize(command: FinalizeVisitSessionCommandDto): FinalizeVisitSessionDto {
        val session = getAuthorizedSession(command.actor, command.sessionId, lock = true)
        if (session.status == FINALIZED) {
            if (session.finalizationIdempotencyKey != command.idempotencyKey) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return finalizedResult(session, command.idempotencyKey)
        }
        val details = visitSessionDetailRepository
            .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(
                command.actor.tenantId,
                session.id,
            )
        if (session.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        requireActiveEntryVariants(command.actor, details.filter { it.lineType != RETURN_LINE && it.requestedQuantity > 0 }.map { it.productVariantId })
        if (!hasCompletedVehicleCheck(session, details)) {
            throw BusinessException(ErrorCode.VISIT_VEHICLE_CHECK_REQUIRED)
        }
        validatePayment(command)
        val finalizedAt = clock.instant()
        val requiresClientSignature = details.any {
            it.lineType in setOf(SALE_LINE, RETURN_LINE) &&
                (it.saleQuantity > 0 || it.backorderQuantity > 0)
        }
        if (
            requiresClientSignature &&
            (
                session.clientConfirmedAt == null ||
                    session.signatureStorageKey == null ||
                    session.signatureSha256 == null
            )
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        resplitCurrentVehicleStock(command.actor, details)
        if (details.none { it.saleQuantity > 0 || it.backorderQuantity > 0 }) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val postedLines = details.filter { it.saleQuantity > 0 }
        if (postedLines.any { it.lineType != SAMPLE_LINE && visitLinePriceService.frozen(it) == null }) {
            throw BusinessException(ErrorCode.VISIT_PRICE_SNAPSHOT_REQUIRED)
        }
        // Samples are separate zero-value accounting documents in the same database transaction.
        val transactions = postedLines.groupBy { it.lineType == SAMPLE_LINE }.map { (samplesOnly, group) ->
                salesTransactionService.create(
                    CreateSalesTransactionCommandDto(
                        actor = command.actor,
                        accountId = session.accountId,
                        visitSessionId = session.id,
                        transactionType = if (samplesOnly) SalesTransactionService.SAMPLE else SalesTransactionService.VISIT_SALE,
                        lines = group.map { line ->
                            SalesLineCommandDto(
                                productVariantId = line.productVariantId,
                                quantity = line.saleQuantity,
                                unitPrice = line.saleUnitPrice ?: BigDecimal.ZERO,
                                lineAction = if (line.lineType == SALE_LINE) {
                                    SalesTransactionService.SALE
                                } else {
                                    line.lineType
                                },
                                sourceVisitSessionDetailId = line.id,
                                originalSalesTransactionDetailId = line.originalSalesTransactionDetailId,
                                returnReasonCode = line.returnReasonCode,
                                unlinkedReturnReason = line.unlinkedReturnReason,
                                priceChangeReason = line.priceChangeReason,
                                frozenPrice = visitLinePriceService.frozen(line),
                            )
                        },
                        discountAmount = command.discountAmount,
                        signatureStorageKey = session.signatureStorageKey,
                        signatureSha256 = session.signatureSha256,
                        transactionAt = finalizedAt,
                        note = command.note,
                        idempotencyKey = "${command.idempotencyKey}:${if (samplesOnly) "samples" else "sales"}",
                    ),
                )
        }
        val orderRequests = details
            .filter { it.backorderQuantity > 0 && it.sourceOrderRequestId == null }
            .map { line ->
                val now = clock.instant()
                OrderRequestEntity(
                    id = UUID.randomUUID(),
                    tenantId = command.actor.tenantId,
                    accountId = session.accountId,
                    currentOwnerUserId = session.salesRepUserId,
                    visitSessionId = session.id,
                    visitSessionDetailId = line.id,
                    courierRequestDetailId = null,
                    productVariantId = line.productVariantId,
                    requestedQuantity = line.backorderQuantity,
                    fulfilledQuantity = 0,
                    fulfillmentMethod = "revisit",
                    status = OPEN,
                    requestedAt = finalizedAt,
                    resolvedAt = null,
                    note = line.note,
                    createdAt = now,
                    updatedAt = now,
                    entityVersion = 0,
                ).also(jpaInsertRepository::insert)
            }
        val saleTransactionId = transactions
            .firstOrNull { it.transactionType in setOf(SalesTransactionService.SALE, SalesTransactionService.SALE_RETURN) }
            ?.id
        val payment = command.paymentAmount?.takeIf { it > BigDecimal.ZERO }?.let { amount ->
            paymentService.create(
                CreatePaymentCommandDto(
                    actor = command.actor,
                    accountId = session.accountId,
                    salesTransactionId = saleTransactionId,
                    paymentMethod = command.paymentMethod!!,
                    amount = amount,
                    paidAt = finalizedAt,
                    reference = command.note,
                    idempotencyKey = "${command.idempotencyKey}:payment",
                ),
            )
        }
        session.status = COMPLETED
        session.finalizedAt = finalizedAt
        session.lastSavedAt = finalizedAt
        session.note = normalize(command.note) ?: session.note
        session.finalizationIdempotencyKey = command.idempotencyKey
        session.saleAmount = transactions.fold(BigDecimal.ZERO) { sum, transaction ->
            sum.add(transaction.subtotalAmount)
        }
        session.returnAmount = transactions.fold(BigDecimal.ZERO) { sum, transaction ->
            sum.add(transaction.discountAmount)
        }
        session.sampleAmount = BigDecimal.ZERO
        session.paymentAmount = payment?.amount ?: BigDecimal.ZERO
        session.receivableBalanceAfter = payment?.balanceAfter
            ?: accountRepository.findByTenantIdAndId(command.actor.tenantId, session.accountId)
                ?.currentReceivableBalance
        session.updatedAt = finalizedAt
        session.visitScheduleId?.let {
            visitScheduleService.completeAutomatically(
                actor = command.actor,
                scheduleId = it,
                salesTransactionId = saleTransactionId,
            )
        }
        audit(command.actor, BusinessAuditAction.VISIT_SESSION_FINALIZED, session.id)
        return FinalizeVisitSessionDto(
            sessionId = session.id,
            status = session.status,
            salesTransactionIds = transactions.map { it.id },
            orderRequestIds = orderRequests.map { it.id },
            paymentId = payment?.id,
        )
    }

    private fun requireActiveEntryVariants(actor: ActorDto, ids: List<UUID>) {
        ids.distinct().sortedBy(UUID::toString).chunked(100).forEach { batch ->
            val variants = productVariantRepository.findAllForEntryUpdate(actor.tenantId, batch)
            if (variants.size != batch.size) throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            if (variants.any { !it.active }) throw BusinessException(ErrorCode.VISIT_VARIANT_INACTIVE)
        }
    }

    private fun finalizedResult(
        session: VisitSessionHeaderEntity,
        idempotencyKey: String,
    ): FinalizeVisitSessionDto {
        val transactions = salesTransactionHeaderRepository
            .findAllByTenantIdAndVisitSessionIdOrderByTransactionAt(
                session.tenantId,
                session.id,
            )
        val orderRequests = orderRequestRepository.findAllByTenantIdAndVisitSessionId(
            session.tenantId,
            session.id,
        )
        val payment = paymentRepository.findByTenantIdAndIdempotencyKey(
            session.tenantId,
            "$idempotencyKey:payment",
        )
        return FinalizeVisitSessionDto(
            sessionId = session.id,
            status = session.status,
            salesTransactionIds = transactions.map { it.id },
            orderRequestIds = orderRequests.map { it.id },
            paymentId = payment?.id,
        )
    }

    private fun getAuthorizedSession(
        actor: ActorDto,
        sessionId: UUID,
        lock: Boolean,
    ): VisitSessionHeaderEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val session = if (lock) {
            visitSessionHeaderRepository.findForUpdate(actor.tenantId, sessionId)
        } else {
            visitSessionHeaderRepository.findById(sessionId).orElse(null)
                ?.takeIf { it.tenantId == actor.tenantId }
        } ?: throw BusinessException(ErrorCode.VISIT_SESSION_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, session.salesRepUserId)
        return session
    }

    private fun getAuthorizedAccount(actor: ActorDto, accountId: UUID) =
        accountRepository.findForUpdate(actor.tenantId, accountId)
            ?.also {
                authorizationService.requireOwnerOrAdmin(actor, it.ownerUserId)
            }
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)

    private fun validatePayment(command: FinalizeVisitSessionCommandDto) {
        val hasMethod = command.paymentMethod != null
        val hasAmount = command.paymentAmount != null
        if (
            hasMethod != hasAmount ||
            command.paymentAmount?.let { it <= BigDecimal.ZERO } == true ||
            command.discountAmount < BigDecimal.ZERO
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun toDetailedDto(session: VisitSessionHeaderEntity): VisitSessionDto {
        val details = visitSessionDetailRepository
            .findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(
                session.tenantId,
                session.id,
            )
        return visitSessionEntityMapper.toDto(session).copy(
            vehicleCheckedAt = session.vehicleCheckedAt,
            preparationConfirmedAt = session.preparationConfirmedAt,
            clientConfirmationMethod = SIGNATURE.takeIf {
                session.clientConfirmedAt != null &&
                    session.signatureStorageKey != null &&
                    session.signatureSha256 != null
            },
            restockCompletedByUserId = session.salesRepUserId.takeIf {
                session.restockCompletedAt != null
            },
            sampleAmount = lineAmount(details, SAMPLE_LINE),
            details = details.map(visitSessionEntityMapper::toDto),
        )
    }

    private fun toPersistedDetailedDto(
        session: VisitSessionHeaderEntity,
    ): VisitSessionDto {
        visitSessionHeaderRepository.flush()
        return toDetailedDto(session)
    }

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun canonicalVisitLineType(lineType: String): String =
        if (lineType == API_SALE_LINE) SALE_LINE else lineType

    private fun clearClientConfirmation(session: VisitSessionHeaderEntity) {
        session.vehicleCheckedAt = null
        session.clientConfirmedAt = null
        session.clientConfirmationMethod = null
        session.signatureStorageKey = null
        session.signatureSha256 = null
    }

    private fun hasCompletedVehicleCheck(
        session: VisitSessionHeaderEntity,
        details: List<VisitSessionDetailEntity>,
    ): Boolean {
        val restockLines = details.filter { it.lineType == SALE_LINE }
        return session.vehicleCheckedAt != null && details.any { it.requestedQuantity > 0 } && restockLines.all {
            it.saleQuantity + it.backorderQuantity == it.requestedQuantity
        }
    }

    private fun formatWon(value: BigDecimal): String =
        koreanWon(value)

    private fun formatQuantity(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.KOREA).format(value)

    private fun lineAmount(
        details: List<VisitSessionDetailEntity>,
        lineType: String,
    ): BigDecimal = details
        .asSequence()
        .filter { it.lineType == lineType }
        .fold(BigDecimal.ZERO) { sum, detail ->
            sum.add(
                (detail.saleUnitPrice ?: BigDecimal.ZERO)
                    .multiply(detail.saleQuantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP),
            )
        }

    private fun resolveLegacyPrice(actor: ActorDto, accountId: UUID, productId: UUID, lineType: String,
        existing: VisitSessionDetailEntity?, original: com.pharmacy.backend.sales.service.LinkedReturnOriginal?,
        actual: BigDecimal?, reason: String?, quantity: Int): VisitLinePriceDto {
        val recommendation = if (lineType == SAMPLE_LINE || original != null || existing?.let(visitLinePriceService::frozen) != null) null
            else recommendedSalePriceService.resolve(actor.tenantId, accountId, listOf(productId),
                includeAccountMapping = lineType == SALE_LINE).getValue(productId)
        return visitLinePriceService.resolve(actor, lineType, existing, recommendation, original, actual, reason, quantity)
    }

    private fun propagateAccountProducts(
        actor: ActorDto,
        accountId: UUID,
        productIds: Set<UUID>,
        existingMappings: Map<UUID, AccountProductMappingEntity>,
        now: java.time.Instant,
    ) {
        val businessDate = now.atZone(ZoneId.of(tenantRepository.findByIdAndStatus(actor.tenantId, ACTIVE)!!.timezone)).toLocalDate()
        productIds.filterNot(existingMappings::containsKey).forEach { productId ->
            AccountProductMappingEntity(
                id = UUID.randomUUID(),
                tenantId = actor.tenantId,
                accountId = accountId,
                productId = productId,
                preferred = false,
                priceFloor = null,
                accountDefaultPrice = null,
                note = null,
                status = ACTIVE,
                accountSalePriceEffectiveFrom = businessDate,
                displayOrder = 100,
                active = true,
                createdByUserId = actor.userId,
                updatedByUserId = actor.userId,
                createdAt = now,
                updatedAt = now,
                entityVersion = 0,
            ).also(jpaInsertRepository::insert)
        }
    }

    private fun preparationMatches(
        currentDetails: List<VisitSessionDetailEntity>,
        canonicalLines: List<CanonicalPreparationLine>,
    ): Boolean {
        val currentLines = currentDetails.filter { it.lineType in PREPARATION_LINE_TYPES }
        if (currentLines.size != canonicalLines.size) return false
        val canonicalByKey = canonicalLines.associateBy {
            it.productVariantId to it.lineType
        }
        return currentLines.all { current ->
            val canonical = canonicalByKey[current.productVariantId to current.lineType]
                ?: return@all false
            current.sourceOrderRequestId == canonical.sourceOrderRequestId &&
            current.requestedQuantity == canonical.requestedQuantity &&
                pricesEqual(current.recommendedUnitPrice, canonical.recommendedUnitPrice) &&
                pricesEqual(current.saleUnitPrice, canonical.saleUnitPrice) &&
                normalize(current.priceChangeReason) == canonical.priceChangeReason &&
                normalize(current.note) == canonical.note &&
                current.originalSalesTransactionDetailId == canonical.originalSalesTransactionDetailId &&
                current.returnReasonCode == canonical.returnReasonCode &&
                current.unlinkedReturnReason == canonical.unlinkedReturnReason &&
                visitLinePriceService.frozen(current) == canonical.price.frozen
        }
    }

    private fun pricesEqual(left: BigDecimal?, right: BigDecimal?): Boolean =
        left != null && right != null && left.compareTo(right) == 0

    private fun resplitCurrentVehicleStock(
        actor: ActorDto,
        details: List<VisitSessionDetailEntity>,
    ) {
        val vehicle = inventoryService.getVehicleLocation(actor)
        details.asSequence()
            .filter { it.lineType == SALE_LINE || it.lineType == SAMPLE_LINE }
            .groupBy(VisitSessionDetailEntity::productVariantId)
            .toSortedMap(compareBy(UUID::toString))
            .forEach { (variantId, variantLines) ->
                val available = inventoryService.getAvailableQuantityForUpdate(
                    actor.tenantId,
                    vehicle.id,
                    variantId,
                )
                if (variantLines.any { it.lineType == SAMPLE_LINE && it.securedQuantity > 0 }
                    && variantLines.any { it.lineType == SALE_LINE && it.securedQuantity > 0 }
                    && variantLines.sumOf { it.securedQuantity.toLong() } > available.coerceAtLeast(0).toLong()) {
                    // A signed sample quantity cannot be silently reduced to make room for sales.
                    val variant = productVariantRepository.findByTenantIdAndId(actor.tenantId, variantId)
                        ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
                    val product = productRepository.findByTenantIdAndId(actor.tenantId, variant.productId)
                        ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
                    val saleQuantity = variantLines.filter { it.lineType == SALE_LINE }.sumOf { it.securedQuantity.toLong() }
                    val sampleQuantity = variantLines.filter { it.lineType == SAMPLE_LINE }.sumOf { it.securedQuantity.toLong() }
                    throw BusinessException(
                        ErrorCode.INVALID_TRANSACTION_STATE,
                        publicMessage = "${productDisplayName(product.name, variant.displayName, separator = " · ")}: 판매 ${saleQuantity}개와 샘플 ${sampleQuantity}개에 필요한 합계 ${saleQuantity + sampleQuantity}개가 차량 가용 ${available.coerceAtLeast(0)}개를 초과했습니다. " +
                            "반품·샘플을 삭제하지 말고 차량 재고를 보충한 뒤 차량확인 → Cart → 서명을 다시 진행해 주세요.",
                    )
                }
                var remaining = available.coerceAtLeast(0)
                variantLines.sortedWith(
                    compareBy<VisitSessionDetailEntity> {
                        if (it.lineType == SALE_LINE) 0 else 1
                    }.thenBy { it.createdAt },
                ).forEach { line ->
                    val fulfilled = minOf(line.securedQuantity, remaining)
                    line.vehicleAvailableSnapshot = available
                    line.saleQuantity = fulfilled
                    line.backorderQuantity = if (line.lineType == SALE_LINE) {
                        line.requestedQuantity - fulfilled
                    } else {
                        0
                    }
                    remaining -= fulfilled
                }
            }
    }

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "visit_session_header",
                entityId = entityId,
            ),
        )
    }

    private companion object {
        const val DRAFT = "draft"
        const val ABANDONED = "abandoned"
        const val COMPLETED = "completed"
        const val FINALIZED = COMPLETED
        const val SIGNATURE = "signature"
        const val SCHEDULED = "scheduled"
        const val OPEN = "open"
        const val ACTIVE = "active"
        const val SALE_LINE = "restock"
        const val API_SALE_LINE = "sale"
        const val RETURN_LINE = "return"
        const val SAMPLE_LINE = "sample"
        val LINE_TYPES = setOf(SALE_LINE, RETURN_LINE, SAMPLE_LINE)
        val PREPARATION_LINE_TYPES = setOf(SALE_LINE, RETURN_LINE)
        const val MAX_PREPARATION_LINES = 100
        const val MAX_HISTORY_RANGE_DAYS = 366L
        const val BATCH_SIZE = 100
        const val DEFAULT_SALE_PRICE_TYPE = "default_sale"
        const val SOURCE_PRIORITY_PRODUCT_DEFAULT = 1
        const val SOURCE_PRIORITY_PRODUCT_PRICE = 2
        const val SOURCE_PRIORITY_ACCOUNT_MAPPING = 3
        const val SOURCE_PRIORITY_RECENT_SALE = 4
    }

    private data class CanonicalPreparationLine(
        val sourceOrderRequestId: UUID?,
        val productVariantId: UUID,
        val productId: UUID,
        val lineType: String,
        val requestedQuantity: Int,
        val recommendedUnitPrice: BigDecimal,
        val saleUnitPrice: BigDecimal,
        val priceChangeReason: String?,
        val price: VisitLinePriceDto,
        val note: String?,
        val originalSalesTransactionDetailId: UUID?,
        val returnReasonCode: String?,
        val unlinkedReturnReason: String?,
    )

}
