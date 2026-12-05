package com.pharmacy.backend.supply.service

import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.common.money.InclusiveWonTax
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductPriceRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.repository.StockBalanceRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementLineEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementLineRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseStatementRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.purchaserequest.service.TradeStatementPartyService
import com.pharmacy.backend.supply.dto.CentralSupplyConfigDto
import com.pharmacy.backend.supply.dto.CreateInternalSupplyDraftCommandDto
import com.pharmacy.backend.supply.dto.InternalReceivableAccountDto
import com.pharmacy.backend.supply.dto.InternalReceivableLedgerDto
import com.pharmacy.backend.supply.dto.InternalSupplyCatalogItemDto
import com.pharmacy.backend.supply.dto.InternalSupplyDto
import com.pharmacy.backend.supply.dto.InternalSupplyLineCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyPackUnitDto
import com.pharmacy.backend.supply.dto.InternalSupplyStateCommandDto
import com.pharmacy.backend.supply.dto.InternalSupplyStatementDto
import com.pharmacy.backend.supply.dto.InternalSupplyStatementLineDto
import com.pharmacy.backend.supply.dto.PostInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReturnInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.ReverseInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.SubmitInternalSupplyCommandDto
import com.pharmacy.backend.supply.dto.UpdateCentralSupplyConfigCommandDto
import com.pharmacy.backend.supply.dto.UpdateInternalSupplyDraftCommandDto
import com.pharmacy.backend.supply.entity.InternalSupplyDetailEntity
import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import com.pharmacy.backend.supply.mapper.InternalSupplyEntityMapper
import com.pharmacy.backend.supply.repository.InternalSupplyDetailRepository
import com.pharmacy.backend.supply.repository.InternalSupplyHeaderRepository
import com.pharmacy.backend.tenant.entity.TenantEntity
import com.pharmacy.backend.tenant.repository.TenantRepository
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class InternalSupplyWorkflowService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val tenantRepository: TenantRepository,
    private val appUserRepository: AppUserRepository,
    private val headerRepository: InternalSupplyHeaderRepository,
    private val detailRepository: InternalSupplyDetailRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val productRepository: ProductRepository,
    private val productPriceRepository: ProductPriceRepository,
    private val packUnitRepository: PackUnitRepository,
    private val stockBalanceRepository: StockBalanceRepository,
    private val inventoryService: InventoryService,
    private val internalSupplySettlementService: InternalSupplySettlementService,
    private val settlementAccountRepository: SupplierPayableAccountRepository,
    private val settlementLedgerRepository: SupplierPayableLedgerRepository,
    private val statementRepository: PurchaseStatementRepository,
    private val statementLineRepository: PurchaseStatementLineRepository,
    private val partyService: TradeStatementPartyService,
    private val mapper: InternalSupplyEntityMapper,
    private val authorizationService: AuthorizationService,
    private val auditService: SecurityAuditService,
    private val auditEvents: AuditEventRepository,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun getConfig(actor: ActorDto): CentralSupplyConfigDto {
        requireInternalSupplyRole(actor)
        return config(tenant(actor.tenantId))
    }

    @Transactional
    fun updateConfig(command: UpdateCentralSupplyConfigCommandDto): CentralSupplyConfigDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        if (command.releaseMode !in RELEASE_MODES || command.reason.isBlank()) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val tenant = tenantRepository.findForCentralSupplyPolicyUpdate(command.actor.tenantId)
            ?: throw BusinessException(ErrorCode.TENANT_NOT_FOUND)
        if (tenant.centralSupplyPolicyVersion != command.expectedVersion) {
            throw BusinessException(ErrorCode.INTERNAL_SUPPLY_VERSION_CONFLICT)
        }
        val now = clock.instant()
        tenant.centralSupplyReleaseMode = command.releaseMode
        tenant.centralSupplyPolicyChangedByUserId = command.actor.userId
        tenant.centralSupplyPolicyChangedAt = now
        tenant.centralSupplyPolicyChangeReason = command.reason.trim()
        audit(
            command.actor,
            ACTION_POLICY_UPDATED,
            tenant.id,
            mapOf(
                "releaseMode" to command.releaseMode,
                "reason" to command.reason.trim(),
                "previousVersion" to command.expectedVersion.toString(),
            ),
        )
        tenantRepository.flush()
        return config(tenant)
    }

    @Transactional(readOnly = true)
    fun catalog(actor: ActorDto, search: String?): List<InternalSupplyCatalogItemDto> {
        requireInternalSupplyRole(actor)
        val central = inventoryService.getLocationByType(actor.tenantId, InventoryService.CENTRAL_LOCATION)
        val normalizedSearch = search?.trim()?.lowercase().orEmpty()
        val variants = productVariantRepository
            .findAllByTenantIdAndActiveTrueOrderByDisplayOrderAsc(actor.tenantId)
        val products = productRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            variants.map { it.productId }.toSet(),
        ).associateBy { it.id }
        val today = businessDate(tenant(actor.tenantId))
        val prices = productPriceRepository.findAllEffectivePrices(
            actor.tenantId,
            products.keys,
            today,
            DISPATCH_PRICE_TYPE,
        ).associateBy { it.productId }
        val balances = if (variants.isEmpty()) emptyMap() else {
            stockBalanceRepository.findAllByTenantIdAndStockLocationIdAndProductVariantIdIn(
                actor.tenantId,
                central.id,
                variants.map { it.id },
            ).associateBy { it.productVariantId }
        }
        val packUnits = if (variants.isEmpty()) emptyMap() else {
            packUnitRepository
                .findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
                    actor.tenantId,
                    variants.map { it.id },
                )
                .asSequence()
                .filter { it.active }
                .groupBy { it.productVariantId }
        }
        return variants.mapNotNull { variant ->
            val product = products[variant.productId] ?: return@mapNotNull null
            val haystack = listOfNotNull(
                product.code,
                product.name,
                product.productNameAbbr,
                variant.sku,
                variant.displayName,
                variant.specificationText,
            ).joinToString(" ").lowercase()
            if (normalizedSearch.isNotEmpty() && normalizedSearch !in haystack) return@mapNotNull null
            InternalSupplyCatalogItemDto(
                productId = product.id,
                productVariantId = variant.id,
                productCode = product.code,
                productName = product.name,
                productNameAbbr = product.productNameAbbr,
                variantName = variant.displayName,
                specification = variant.specificationText,
                unitCode = product.baseUnitCode,
                centralStockQuantity = balances[variant.id]?.quantity ?: 0,
                suggestedDispatchUnitPrice = prices[product.id]?.dispatchUnitPrice,
                packUnits = packUnits[variant.id].orEmpty().map { pack ->
                    InternalSupplyPackUnitDto(
                        id = pack.id,
                        name = pack.name,
                        unitCode = pack.unitCode,
                        conversionQuantity = pack.conversionQuantity,
                    )
                },
            )
        }
    }

    @Transactional
    fun createDraft(command: CreateInternalSupplyDraftCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SALES_REP_ROLE)
        validateLines(command.lines)
        auditEvents.acquireIdempotencyLock(command.actor.tenantId, ACTION_CREATED, command.idempotencyKey)
        val requestHash = createCommandHash(command)
        headerRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            val hasReceipt = validateReceipt(command.actor, ACTION_CREATED, command.idempotencyKey, existing.id, requestHash)
            if (existing.salesRepUserId != command.actor.userId || (!hasReceipt && !matches(existing, command))) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return detailed(existing)
        }
        val tenant = tenant(command.actor.tenantId)
        val releaseMode = tenant.centralSupplyReleaseMode.takeIf { it in RELEASE_MODES }
            ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_POLICY_NOT_CONFIGURED)
        val central = inventoryService.getLocationByType(command.actor.tenantId, InventoryService.CENTRAL_LOCATION)
        val vehicle = inventoryService.getVehicleLocation(command.actor)
        val now = clock.instant()
        val header = InternalSupplyHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            fromStockLocationId = central.id,
            toStockLocationId = vehicle.id,
            originalTransactionId = null,
            status = DRAFT,
            supplyDate = command.supplyDate,
            totalValue = BigDecimal.ZERO,
            postedAt = null,
            postedByUserId = null,
            receivedAt = null,
            receivedByUserId = null,
            receiptIdempotencyKey = null,
            idempotencyKey = command.idempotencyKey,
            note = normalize(command.note),
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            salesRepUserId = command.actor.userId,
            releaseModeSnapshot = releaseMode,
            updatedByUserId = command.actor.userId,
        )
        jpaInsertRepository.insert(header)
        val details = buildDraftDetails(header, command.lines, now)
        header.totalValue = details.sumOf(InternalSupplyDetailEntity::amount)
        audit(
            command.actor,
            ACTION_CREATED,
            header.id,
            mapOf(
                "releaseModeSnapshot" to releaseMode,
                "lineCount" to details.size.toString(),
            ),
            command.idempotencyKey,
            requestHash,
        )
        headerRepository.flush()
        return detailed(header, details)
    }

    @Transactional
    fun updateDraft(command: UpdateInternalSupplyDraftCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SALES_REP_ROLE)
        validateLines(command.lines)
        val header = lockOwned(command.actor, command.supplyId)
        requireVersion(header, command.expectedVersion)
        if (header.status !in setOf(DRAFT, RETURNED)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val returning = header.status == RETURNED
        detailRepository.deleteAllByTenantIdAndInternalSupplyId(header.tenantId, header.id)
        detailRepository.flush()
        val now = clock.instant()
        val details = buildDraftDetails(header, command.lines, now)
        header.supplyDate = command.supplyDate
        header.note = normalize(command.note)
        header.totalValue = details.sumOf(InternalSupplyDetailEntity::amount)
        header.status = DRAFT
        clearNegativeStockConfirmation(header)
        if (returning) header.revisionNo += 1
        header.updatedAt = now
        header.updatedByUserId = command.actor.userId
        audit(
            command.actor,
            ACTION_DRAFT_UPDATED,
            header.id,
            mapOf("revisionNo" to header.revisionNo.toString()),
        )
        headerRepository.flush()
        return detailed(header, details)
    }

    @Transactional
    fun submit(command: SubmitInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SALES_REP_ROLE)
        auditEvents.acquireIdempotencyLock(command.actor.tenantId, ACTION_SUBMITTED, command.idempotencyKey)
        val header = lockOwned(command.actor, command.supplyId)
        val requestHash = commandHash(listOf(command.supplyId, command.expectedVersion, command.negativeStockConfirmed,
            normalize(command.negativeStockReasonCode), normalize(command.negativeStockReasonDetail)))
        val hasReceipt = validateReceipt(command.actor, ACTION_SUBMITTED, command.idempotencyKey, header.id, requestHash)
        if (header.submitIdempotencyKey == command.idempotencyKey && header.status in APPROVAL_ACTIVE_STATES) {
            if (!hasReceipt) validateLegacyNegativeReplay(header, command.negativeStockConfirmed,
                command.negativeStockReasonCode, command.negativeStockReasonDetail)
            return detailed(header)
        }
        requireVersion(header, command.expectedVersion)
        if (header.releaseModeSnapshot != ADMIN_APPROVAL || header.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        val supplyDetails = details(header)
        if (supplyDetails.isEmpty()) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val hasNegativeStock = supplyDetails.any { detail ->
            inventoryService.getAvailableQuantityForUpdate(
                header.tenantId,
                header.fromStockLocationId,
                detail.productVariantId,
            ) < detail.quantity
        }
        if (hasNegativeStock) {
            validateNegativeConfirmation(
                command.negativeStockConfirmed,
                command.negativeStockReasonCode,
                command.negativeStockReasonDetail,
            )
            recordNegativeStockConfirmation(
                header,
                command.negativeStockReasonCode!!,
                command.negativeStockReasonDetail,
                command.actor,
                now,
            )
        } else {
            clearNegativeStockConfirmation(header)
        }
        header.status = SUBMITTED
        header.submittedAt = now
        header.submitIdempotencyKey = command.idempotencyKey
        header.reviewStartedAt = null
        header.reviewedByUserId = null
        header.returnedAt = null
        header.returnReason = null
        header.updatedAt = now
        header.updatedByUserId = command.actor.userId
        audit(command.actor, ACTION_SUBMITTED, header.id, idempotencyKey = command.idempotencyKey, payloadHash = requestHash)
        headerRepository.flush()
        return detailed(header)
    }

    @Transactional
    fun beginReview(command: InternalSupplyStateCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        val header = lock(command.actor.tenantId, command.supplyId)
        if (
            header.status == ADMIN_REVIEWING &&
            header.reviewedByUserId == command.actor.userId &&
            header.reviewIdempotencyKey == command.idempotencyKey
        ) {
            return detailed(header)
        }
        requireVersion(header, command.expectedVersion)
        if (header.releaseModeSnapshot != ADMIN_APPROVAL || header.status != SUBMITTED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        header.status = ADMIN_REVIEWING
        header.reviewStartedAt = now
        header.reviewedByUserId = command.actor.userId
        header.reviewIdempotencyKey = command.idempotencyKey
        header.updatedAt = now
        header.updatedByUserId = command.actor.userId
        audit(command.actor, ACTION_REVIEW_STARTED, header.id)
        headerRepository.flush()
        return detailed(header)
    }

    @Transactional
    fun returnForCorrection(command: ReturnInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        if (command.reason.isBlank()) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val header = lock(command.actor.tenantId, command.supplyId)
        if (header.status == RETURNED && header.returnIdempotencyKey == command.idempotencyKey) {
            return detailed(header)
        }
        requireVersion(header, command.expectedVersion)
        if (header.status != ADMIN_REVIEWING || header.reviewedByUserId != command.actor.userId) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        header.status = RETURNED
        header.returnedAt = now
        header.returnReason = command.reason.trim()
        header.returnIdempotencyKey = command.idempotencyKey
        header.updatedAt = now
        header.updatedByUserId = command.actor.userId
        audit(
            command.actor,
            ACTION_RETURNED,
            header.id,
            mapOf("reason" to command.reason.trim()),
        )
        headerRepository.flush()
        return detailed(header)
    }

    @Transactional
    fun postImmediate(command: PostInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SALES_REP_ROLE)
        val key = command.idempotencyKey?.takeIf(String::isNotBlank)
            ?: throw BusinessException(ErrorCode.VALIDATION_FAILED)
        auditEvents.acquireIdempotencyLock(command.actor.tenantId, ACTION_POSTED, key)
        val header = lockOwned(command.actor, command.supplyId)
        val hasReceipt = validateReceipt(command.actor, ACTION_POSTED, key, header.id, postCommandHash(command))
        if (header.status == POSTED && header.postIdempotencyKey == key) {
            if (!hasReceipt) {
                if (header.postedByUserId != command.actor.userId) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                validateLegacyNegativeReplay(header, command.negativeStockConfirmed,
                    command.negativeStockReasonCode, command.negativeStockReasonDetail)
            }
            return detailed(header)
        }
        if (header.releaseModeSnapshot != IMMEDIATE || header.status != DRAFT) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        requireVersion(header, requireNotNull(command.expectedVersion))
        return postAtomic(header, command, command.actor)
    }

    @Transactional
    fun approve(command: PostInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        val key = command.idempotencyKey?.takeIf(String::isNotBlank)
            ?: throw BusinessException(ErrorCode.VALIDATION_FAILED)
        auditEvents.acquireIdempotencyLock(command.actor.tenantId, ACTION_POSTED, key)
        val header = lock(command.actor.tenantId, command.supplyId)
        val hasReceipt = validateReceipt(command.actor, ACTION_POSTED, key, header.id, postCommandHash(command))
        if (header.status == POSTED && header.postIdempotencyKey == key) {
            if (!hasReceipt) {
                if (header.postedByUserId != command.actor.userId) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                validateLegacyNegativeReplay(header, command.negativeStockConfirmed,
                    command.negativeStockReasonCode, command.negativeStockReasonDetail)
            }
            return detailed(header)
        }
        if (
            header.releaseModeSnapshot != ADMIN_APPROVAL ||
            header.status != ADMIN_REVIEWING ||
            header.reviewedByUserId != command.actor.userId
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        requireVersion(header, requireNotNull(command.expectedVersion))
        return postAtomic(header, command, command.actor)
    }

    @Transactional
    fun reverse(command: ReverseInternalSupplyCommandDto): InternalSupplyDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        if (command.reason.isBlank()) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        headerRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (existing.originalTransactionId != command.supplyId) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return detailed(existing)
        }
        val original = lock(command.actor.tenantId, command.supplyId)
        if (original.status != POSTED || original.originalTransactionId != null) {
            throw BusinessException(ErrorCode.OPERATION_ALREADY_REVERSED)
        }
        val originalDetails = details(original)
        val now = clock.instant()
        original.status = REVERSED
        original.updatedAt = now
        original.updatedByUserId = command.actor.userId
        val reversal = InternalSupplyHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = original.tenantId,
            fromStockLocationId = requireNotNull(original.toStockLocationId),
            toStockLocationId = original.fromStockLocationId,
            originalTransactionId = original.id,
            status = POSTED,
            supplyDate = original.supplyDate,
            totalValue = original.totalValue.negate(),
            postedAt = now,
            postedByUserId = command.actor.userId,
            receivedAt = null,
            receivedByUserId = null,
            receiptIdempotencyKey = null,
            idempotencyKey = command.idempotencyKey,
            note = command.reason.trim(),
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
            salesRepUserId = original.salesRepUserId,
            releaseModeSnapshot = original.releaseModeSnapshot,
            updatedByUserId = command.actor.userId,
            postIdempotencyKey = command.idempotencyKey,
        )
        jpaInsertRepository.insert(reversal)
        val reversalDetails = originalDetails.map { source ->
            InternalSupplyDetailEntity(
                id = UUID.randomUUID(),
                tenantId = source.tenantId,
                internalSupplyId = reversal.id,
                productVariantId = source.productVariantId,
                quantity = source.quantity,
                unitCostSnapshot = source.unitCostSnapshot,
                dispatchUnitPriceSnapshot = source.dispatchUnitPriceSnapshot,
                suggestedDispatchUnitPriceSnapshot = source.suggestedDispatchUnitPriceSnapshot,
                dispatchPriceChangeReasonCode = source.dispatchPriceChangeReasonCode,
                dispatchPriceChangeReasonDetail = source.dispatchPriceChangeReasonDetail,
                amount = source.amount.negate(),
                createdAt = now,
                productPriceId = source.productPriceId,
                companyCostAmount = source.companyCostAmount.negate(),
                companyMarginAmount = source.companyMarginAmount.negate(),
            ).also { detail ->
                applyPair(
                    header = reversal,
                    detail = detail,
                    occurredAt = now,
                    keyPrefix = command.idempotencyKey,
                    allowNegativeSource = false,
                    reversalOfSourceMovementId = source.destinationInventoryMovementId
                        ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE),
                    reversalOfDestinationMovementId = source.sourceInventoryMovementId
                        ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE),
                )
                jpaInsertRepository.insert(detail)
            }
        }
        val account = internalSupplySettlementService.accountForUpdate(original.tenantId, original.salesRepUserId, now)
        val previousBalance = account.currentPayableAmountCache
        val ledger = internalSupplySettlementService.append(
            header = reversal,
            account = account,
            amountDelta = original.totalValue.negate(),
            entryType = INTERNAL_SUPPLY_REVERSAL,
            actorUserId = command.actor.userId,
            idempotencyKey = command.idempotencyKey,
            remark = command.reason.trim(),
            occurredAt = now,
            reversalOf = original.internalReceivableLedgerId,
        )
        val statement = issueStatement(
            header = reversal,
            supplyDetails = reversalDetails,
            previousBalance = previousBalance,
            currentBalance = account.currentPayableAmountCache,
            issuedByUserId = command.actor.userId,
            issuedAt = now,
            reversalOf = original.finalTradeStatementId,
        )
        reversal.internalReceivableLedgerId = ledger.id
        reversal.finalTradeStatementId = statement.id
        audit(
            command.actor,
            ACTION_REVERSED,
            reversal.id,
            mapOf("reversalOfInternalSupplyId" to original.id.toString()),
        )
        headerRepository.flush()
        return detailed(reversal, reversalDetails)
    }

    @Transactional(readOnly = true)
    fun listInternalReceivables(
        actor: ActorDto,
        page: Int,
        size: Int,
    ): PageResultDto<InternalReceivableAccountDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val accounts = settlementAccountRepository.findAllByTenantIdAndSettlementAccountTypeOrderByUpdatedAtDesc(
            actor.tenantId,
            TENANT_INTERNAL_RECEIVABLE,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt", "id")),
        )
        val users = appUserRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            accounts.content.map { it.responsibleUserId },
        ).associateBy { it.id }
        return PageResultDto(
            items = accounts.content.map { account ->
                InternalReceivableAccountDto(
                    id = account.id,
                    responsibleUserId = account.responsibleUserId,
                    responsibleUserName = users[account.responsibleUserId]?.displayName.orEmpty(),
                    currentReceivableAmount = account.currentPayableAmountCache,
                    version = account.payableVersion,
                    updatedAt = account.updatedAt,
                )
            },
            page = accounts.number,
            size = accounts.size,
            totalElements = accounts.totalElements,
            totalPages = accounts.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun internalReceivableLedger(
        actor: ActorDto,
        accountId: UUID,
        page: Int,
        size: Int,
    ): PageResultDto<InternalReceivableLedgerDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val account = settlementAccountRepository.findByTenantIdAndIdAndSettlementAccountType(
            actor.tenantId,
            accountId,
            TENANT_INTERNAL_RECEIVABLE,
        ) ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
        val ledger = settlementLedgerRepository.findAllByTenantIdAndSupplierPayableAccountId(
            actor.tenantId,
            account.id,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "ledgerSequenceNo")),
        )
        return PageResultDto(
            items = ledger.content.map { entry ->
                InternalReceivableLedgerDto(
                    id = entry.id,
                    accountId = entry.supplierPayableAccountId,
                    entryType = entry.entryType,
                    amountDelta = entry.amountDelta,
                    balanceAfter = entry.balanceAfter,
                    sourceInternalSupplyId = entry.sourceInternalSupplyId,
                    occurredAt = entry.createdAt,
                    remark = entry.remark,
                    goodsSettlementAmount = entry.goodsSettlementAmount,
                    shippingFee = entry.shippingFee,
                )
            },
            page = ledger.number,
            size = ledger.size,
            totalElements = ledger.totalElements,
            totalPages = ledger.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, supplyId: UUID): InternalSupplyDto {
        requireInternalSupplyRole(actor)
        val header = headerRepository.findByTenantIdAndId(actor.tenantId, supplyId)
            ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NOT_FOUND)
        if (actor.role == AuthorizationService.SALES_REP_ROLE && header.salesRepUserId != actor.userId) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return detailed(header)
    }

    @Transactional(readOnly = true)
    fun statement(actor: ActorDto, supplyId: UUID): InternalSupplyStatementDto {
        val supply = get(actor, supplyId)
        val statement = statementRepository
            .findFirstByTenantIdAndSourceInternalSupplyIdOrderByVersionNoDesc(actor.tenantId, supply.id)
            ?: throw BusinessException(ErrorCode.PURCHASE_STATEMENT_NOT_FOUND)
        val lines = statementLineRepository.findAllByTenantIdAndPurchaseStatementIdOrderByLineNoAsc(
            actor.tenantId,
            statement.id,
        )
        return InternalSupplyStatementDto(
            id = statement.id,
            statementNo = statement.statementNo,
            status = statement.statementStatus,
            statementDate = statement.statementDate,
            sellerName = statement.supplierNameSnapshot,
            sellerRegistrationNoSnapshot = statement.supplierRegistrationNoSnapshot,
            buyerName = statement.buyerLegalNameSnapshot,
            buyerRegistrationNoSnapshot = statement.buyerRegistrationNoSnapshot,
            responsibleUserName = statement.responsibleUserNameSnapshot,
            totalAmount = statement.totalAmount,
            supplyAmount = statement.supplyAmount,
            vatAmount = statement.vatAmount,
            previousReceivableBalance = statement.previousPayableBalanceSnapshot,
            currentReceivableBalance = statement.currentPayableBalanceSnapshot,
            reversalOfStatementId = statement.reversalOfTradeStatementId,
            lines = lines.map { line ->
                InternalSupplyStatementLineDto(
                    lineNo = line.lineNo,
                    productCode = line.productCodeSnapshot,
                    productName = line.productNameSnapshot,
                    variantName = line.variantNameSnapshot,
                    unitCode = line.baseUnitCodeSnapshot,
                    quantity = line.quantityBase,
                    unitPrice = line.baseUnitPriceSnapshot,
                    amount = line.lineAmount,
                    enteredQuantitySnapshot = line.enteredQuantitySnapshot,
                    packUnitNameSnapshot = line.packUnitNameSnapshot,
                    packUnitCodeSnapshot = line.packUnitCodeSnapshot,
                    baseUnitsPerPackSnapshot = line.baseUnitsPerPackSnapshot,
                    packUnitPriceSnapshot = line.packUnitPriceSnapshot,
                    packInputDescriptionSnapshot = line.packInputDescriptionSnapshot,
                )
            },
        )
    }

    private fun postAtomic(
        header: InternalSupplyHeaderEntity,
        command: PostInternalSupplyCommandDto,
        actor: ActorDto,
    ): InternalSupplyDto {
        val idempotencyKey = command.idempotencyKey?.takeIf(String::isNotBlank)
            ?: throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val supplyDetails = details(header)
        if (supplyDetails.isEmpty()) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val now = clock.instant()
        val shortages = supplyDetails.filter { detail ->
            inventoryService.getAvailableQuantityForUpdate(
                header.tenantId,
                header.fromStockLocationId,
                detail.productVariantId,
            ) < detail.quantity
        }
        if (shortages.isNotEmpty()) {
            if (command.negativeStockConfirmed) {
                validateNegativeConfirmation(
                    command.negativeStockConfirmed,
                    command.negativeStockReasonCode,
                    command.negativeStockReasonDetail,
                )
                recordNegativeStockConfirmation(
                    header,
                    command.negativeStockReasonCode!!,
                    command.negativeStockReasonDetail,
                    actor,
                    now,
                )
            } else if (!hasValidNegativeStockConfirmation(header)) {
                throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NEGATIVE_CONFIRMATION_REQUIRED)
            }
        }
        header.postedAt = now
        header.postedByUserId = actor.userId
        header.postIdempotencyKey = idempotencyKey
        supplyDetails.forEach { detail ->
            val source = stockBalanceRepository.findForUpdate(
                header.tenantId,
                header.fromStockLocationId,
                detail.productVariantId,
            )
            detail.unitCostSnapshot = source?.averageCompanyCost ?: ZERO_COST
            detail.companyCostAmount = detail.unitCostSnapshot
                .multiply(detail.quantity.toBigDecimal())
                .setScale(0, RoundingMode.HALF_UP)
            detail.companyMarginAmount = detail.amount.subtract(detail.companyCostAmount)
            applyPair(
                header,
                detail,
                now,
                idempotencyKey,
                allowNegativeSource = shortages.any { it.id == detail.id },
            )
        }
        val account = internalSupplySettlementService.accountForUpdate(header.tenantId, header.salesRepUserId, now)
        val previousBalance = account.currentPayableAmountCache
        val ledger = internalSupplySettlementService.append(
            header = header,
            account = account,
            amountDelta = header.totalValue,
            entryType = INTERNAL_SUPPLY_POSTING,
            actorUserId = actor.userId,
            idempotencyKey = idempotencyKey,
            remark = header.note,
            occurredAt = now,
        )
        val statement = issueStatement(
            header = header,
            supplyDetails = supplyDetails,
            previousBalance = previousBalance,
            currentBalance = account.currentPayableAmountCache,
            issuedByUserId = actor.userId,
            issuedAt = now,
        )
        header.internalReceivableLedgerId = ledger.id
        header.finalTradeStatementId = statement.id
        header.status = POSTED
        header.updatedAt = now
        header.updatedByUserId = actor.userId
        audit(
            actor,
            ACTION_POSTED,
            header.id,
            mapOf(
                "releaseModeSnapshot" to header.releaseModeSnapshot,
                "negativeStock" to shortages.isNotEmpty().toString(),
                "statementId" to statement.id.toString(),
                "internalReceivableLedgerId" to ledger.id.toString(),
            ),
            idempotencyKey,
            postCommandHash(command),
        )
        headerRepository.flush()
        return detailed(header, supplyDetails)
    }

    private fun buildDraftDetails(
        header: InternalSupplyHeaderEntity,
        lines: List<InternalSupplyLineCommandDto>,
        now: Instant,
    ): List<InternalSupplyDetailEntity> {
        val variants = productVariantRepository.findAllByTenantIdAndIdIn(
            header.tenantId,
            lines.map { it.productVariantId },
        ).associateBy { it.id }
        if (variants.size != lines.map { it.productVariantId }.toSet().size) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val prices = productPriceRepository.findAllEffectivePrices(
            header.tenantId,
            variants.values.map { it.productId }.toSet(),
            header.supplyDate,
            DISPATCH_PRICE_TYPE,
        ).associateBy { it.productId }
        if (prices.size != variants.values.map { it.productId }.toSet().size) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        return lines.map { line ->
            val variant = variants.getValue(line.productVariantId)
            val price = prices.getValue(variant.productId)
            val suggested = price.dispatchUnitPrice
            val finalPrice = line.finalDispatchUnitPrice ?: suggested
            validatePriceReason(line, suggested, finalPrice)
            val amount = finalPrice.multiply(line.quantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP)
            InternalSupplyDetailEntity(
                id = UUID.randomUUID(),
                tenantId = header.tenantId,
                internalSupplyId = header.id,
                productVariantId = line.productVariantId,
                quantity = line.quantity,
                unitCostSnapshot = ZERO_COST,
                dispatchUnitPriceSnapshot = finalPrice,
                suggestedDispatchUnitPriceSnapshot = suggested,
                dispatchPriceChangeReasonCode = normalize(line.priceChangeReasonCode),
                dispatchPriceChangeReasonDetail = normalize(line.priceChangeReasonDetail),
                amount = amount,
                createdAt = now,
                productPriceId = price.id,
                companyCostAmount = BigDecimal.ZERO,
                companyMarginAmount = amount,
            ).also(jpaInsertRepository::insert)
        }
    }

    private fun applyPair(
        header: InternalSupplyHeaderEntity,
        detail: InternalSupplyDetailEntity,
        occurredAt: Instant,
        keyPrefix: String,
        allowNegativeSource: Boolean,
        reversalOfSourceMovementId: UUID? = null,
        reversalOfDestinationMovementId: UUID? = null,
    ) {
        detail.sourceInventoryMovementId = inventoryService.applyMovement(
            InventoryMovementCommandDto(
                tenantId = header.tenantId,
                stockLocationId = header.fromStockLocationId,
                productVariantId = detail.productVariantId,
                movementType = InventoryService.SUPPLY_OUT,
                signedQuantity = -detail.quantity,
                unitCostSnapshot = detail.unitCostSnapshot,
                internalSupplyUnitCostSnapshot = detail.dispatchUnitPriceSnapshot,
                sourceType = INTERNAL_SUPPLY_SOURCE,
                sourceId = header.id,
                sourceLineId = detail.id,
                transferGroupId = header.id,
                reversalOfInventoryMovementId = reversalOfSourceMovementId,
                occurredAt = occurredAt,
                idempotencyKey = "$keyPrefix:out:${detail.id}",
                createdByUserId = requireNotNull(header.postedByUserId),
                allowNegativeStock = allowNegativeSource,
            ),
        ).id
        detail.destinationInventoryMovementId = inventoryService.applyMovement(
            InventoryMovementCommandDto(
                tenantId = header.tenantId,
                stockLocationId = requireNotNull(header.toStockLocationId),
                productVariantId = detail.productVariantId,
                movementType = InventoryService.SUPPLY_IN,
                signedQuantity = detail.quantity,
                unitCostSnapshot = detail.unitCostSnapshot,
                internalSupplyUnitCostSnapshot = detail.dispatchUnitPriceSnapshot,
                sourceType = INTERNAL_SUPPLY_SOURCE,
                sourceId = header.id,
                sourceLineId = detail.id,
                transferGroupId = header.id,
                reversalOfInventoryMovementId = reversalOfDestinationMovementId,
                occurredAt = occurredAt,
                idempotencyKey = "$keyPrefix:in:${detail.id}",
                createdByUserId = requireNotNull(header.postedByUserId),
            ),
        ).id
    }

    private fun issueStatement(
        header: InternalSupplyHeaderEntity,
        supplyDetails: List<InternalSupplyDetailEntity>,
        previousBalance: BigDecimal,
        currentBalance: BigDecimal,
        issuedByUserId: UUID,
        issuedAt: Instant,
        reversalOf: UUID? = null,
    ): PurchaseStatementEntity {
        statementRepository.findFirstByTenantIdAndSourceInternalSupplyIdOrderByVersionNoDesc(
            header.tenantId,
            header.id,
        )?.let { return it }
        val responsible = appUserRepository.findByTenantIdAndId(header.tenantId, header.salesRepUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val seller = partyService.tenant(header.tenantId)
        val buyer = partyService.salesRep(header.tenantId, header.salesRepUserId)
        val variants = if (supplyDetails.isEmpty()) emptyMap() else {
            productVariantRepository.findAllByTenantIdAndIdIn(
                header.tenantId,
                supplyDetails.map { it.productVariantId },
            ).associateBy { it.id }
        }
        val products = if (variants.isEmpty()) emptyMap() else {
            productRepository.findAllByTenantIdAndIdIn(
                header.tenantId,
                variants.values.map { it.productId }.toSet(),
            ).associateBy { it.id }
        }
        val originalStatement = reversalOf?.let { id ->
            statementRepository.findByTenantIdAndId(header.tenantId, id)
                ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val originalTaxLines = originalStatement?.let { original ->
            statementLineRepository.findAllByTenantIdAndPurchaseStatementIdOrderByLineNoAsc(
                header.tenantId, original.id,
            ).associateBy { it.productVariantId }
        }
        val statementId = deterministicId("trade-statement:internal-supply:${header.id}")
        val statement = PurchaseStatementEntity(
            id = statementId,
            tenantId = header.tenantId,
            statementNo = "IS-${header.internalSupplyNo.removePrefix("IS-")}",
            versionNo = 1,
            statementStatus = FINAL,
            purchaseRequestHeaderId = null,
            requestRevisionNoSnapshot = header.revisionNo,
            purchaseTransactionId = null,
            supplierId = null,
            supplierNameSnapshot = seller.legalName,
            supplierRegistrationNoSnapshot = seller.registrationNo,
            supplierBusinessTypeSnapshot = seller.businessType,
            supplierBusinessItemSnapshot = seller.businessItem,
            supplierRepresentativeNameSnapshot = seller.representativeName,
            supplierAddressSnapshot = seller.address,
            buyerTenantId = buyer.tenantId,
            buyerLegalNameSnapshot = buyer.legalName,
            buyerRegistrationNoSnapshot = buyer.registrationNo,
            buyerBusinessTypeSnapshot = buyer.businessType,
            buyerBusinessItemSnapshot = buyer.businessItem,
            buyerRepresentativeNameSnapshot = buyer.representativeName,
            buyerAddressSnapshot = buyer.address,
            responsibleUserId = responsible.id,
            responsibleUserNameSnapshot = responsible.displayName,
            deliveryStockLocationId = requireNotNull(header.toStockLocationId),
            deliveryLocationNameSnapshot = null,
            receiverNameSnapshot = responsible.displayName,
            statementDate = header.supplyDate,
            supplyAmount = originalStatement?.supplyAmount?.negate() ?: InclusiveWonTax.split(header.totalValue).supply,
            vatAmount = originalStatement?.vatAmount?.negate() ?: InclusiveWonTax.split(header.totalValue).vat,
            totalAmount = header.totalValue,
            previousPayableBalanceSnapshot = previousBalance,
            currentPayableBalanceSnapshot = currentBalance,
            issuedByUserId = issuedByUserId,
            issuedAt = issuedAt,
            voidedByUserId = null,
            voidedAt = null,
            voidReason = null,
            statementTypeCode = INTERNAL_SUPPLY_SOURCE,
            sourceInternalSupplyId = header.id,
            sellerPartyType = seller.partyType,
            sellerTenantId = seller.tenantId,
            sellerSalesRepUserId = seller.salesRepUserId,
            buyerPartyType = buyer.partyType,
            buyerAccountId = buyer.accountId,
            buyerSalesRepUserId = buyer.salesRepUserId,
            reversalOfTradeStatementId = reversalOf,
            payloadHash = hash(
                "${header.id}|${header.revisionNo}|${header.totalValue}|${supplyDetails.joinToString { "${it.id}:${it.amount}" }}",
            ),
        )
        jpaInsertRepository.insert(statement)
        val taxes = if (originalTaxLines == null) {
            InclusiveWonTax.allocate(supplyDetails.map { it.amount }, statement.supplyAmount)
        } else {
            supplyDetails.map { detail ->
                val original = originalTaxLines[detail.productVariantId]
                    ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                InclusiveWonTax.Split(original.lineSupplyAmount.negate(), original.lineVatAmount.negate())
            }
        }
        val lines = supplyDetails.mapIndexed { index, detail ->
            val variant = variants[detail.productVariantId]
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val product = products[variant.productId]
                ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
            val originalLine = originalTaxLines?.get(detail.productVariantId)
            PurchaseStatementLineEntity(
                id = deterministicId("trade-statement-line:$statementId:${detail.id}"),
                tenantId = header.tenantId,
                purchaseStatementId = statementId,
                lineNo = index + 1,
                lineType = CHARGEABLE,
                purchaseRequestDetailId = null,
                purchaseTransactionDetailId = null,
                productCodeSnapshot = if (originalLine != null) originalLine.productCodeSnapshot else product.code ?: variant.sku,
                productNameSnapshot = originalLine?.productNameSnapshot ?: product.name,
                variantNameSnapshot = if (originalLine != null) originalLine.variantNameSnapshot else variant.displayName,
                enteredQuantitySnapshot = if (originalLine != null) originalLine.enteredQuantitySnapshot else kotlin.math.abs(detail.quantity),
                packUnitNameSnapshot = if (originalLine != null) originalLine.packUnitNameSnapshot else product.baseUnitCode,
                packUnitCodeSnapshot = if (originalLine != null) originalLine.packUnitCodeSnapshot else product.baseUnitCode,
                baseUnitsPerPackSnapshot = if (originalLine != null) originalLine.baseUnitsPerPackSnapshot else 1,
                quantityBase = detail.quantity,
                baseUnitCodeSnapshot = originalLine?.baseUnitCodeSnapshot ?: product.baseUnitCode,
                baseUnitPriceSnapshot = originalLine?.baseUnitPriceSnapshot ?: detail.dispatchUnitPriceSnapshot,
                packUnitPriceSnapshot = if (originalLine != null) originalLine.packUnitPriceSnapshot else detail.dispatchUnitPriceSnapshot,
                lineAmount = detail.amount,
                packInputDescriptionSnapshot = if (originalLine != null) originalLine.packInputDescriptionSnapshot else "${kotlin.math.abs(detail.quantity)}${product.baseUnitCode}",
                promotionMemoSnapshot = detail.dispatchPriceChangeReasonDetail,
                sourceInternalSupplyDetailId = detail.id,
                productId = product.id,
                productVariantId = variant.id,
                productNameAbbrSnapshot = if (originalLine != null) originalLine.productNameAbbrSnapshot else product.productNameAbbr,
                specificationSnapshot = if (originalLine != null) originalLine.specificationSnapshot else variant.specificationText,
                priceBasisCode = "dispatch_unit_price",
                lineSupplyAmount = taxes[index].supply,
                lineVatAmount = taxes[index].vat,
            )
        }
        jpaInsertRepository.insertAll(lines)
        return statement
    }

    private fun createCommandHash(command: CreateInternalSupplyDraftCommandDto): String = commandHash(
        listOf(command.supplyDate, normalize(command.note)) + command.lines.flatMap { line ->
            listOf(line.productVariantId, line.quantity, line.finalDispatchUnitPrice?.stripTrailingZeros()?.toPlainString(),
                normalize(line.priceChangeReasonCode), normalize(line.priceChangeReasonDetail))
        },
    )

    private fun postCommandHash(command: PostInternalSupplyCommandDto): String = commandHash(
        listOf(command.supplyId, command.expectedVersion, command.negativeStockConfirmed,
            normalize(command.negativeStockReasonCode), normalize(command.negativeStockReasonDetail)),
    )

    private fun commandHash(values: List<Any?>): String = hash(values.joinToString("") { value ->
        value?.toString()?.let { "${it.length}:$it" } ?: "-1:"
    })

    private fun validateReceipt(actor: ActorDto, action: String, key: String, entityId: UUID, requestHash: String): Boolean {
        val receipt = auditEvents.findByTenantIdAndActionAndIdempotencyKey(actor.tenantId, action, key) ?: return false
        if (receipt.actorUserId != actor.userId || receipt.entityId != entityId || receipt.payloadHash != requestHash) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
        return true
    }

    private fun validateLegacyNegativeReplay(header: InternalSupplyHeaderEntity, confirmed: Boolean, code: String?, detail: String?) {
        // Before receipts, only the persisted confirmation can establish the command's known fields.
        if ((confirmed && (!header.negativeStockConfirmed || normalize(code) != header.negativeStockReasonCode ||
                normalize(detail) != header.negativeStockReasonDetail)) ||
            (!confirmed && (normalize(code) != null || normalize(detail) != null))) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
    }

    private fun matches(
        existing: InternalSupplyHeaderEntity,
        command: CreateInternalSupplyDraftCommandDto,
    ): Boolean {
        if (existing.supplyDate != command.supplyDate || existing.note != normalize(command.note)) return false
        val existingLines = details(existing)
        return existingLines.size == command.lines.size && existingLines.zip(command.lines).all { (detail, line) ->
            detail.productVariantId == line.productVariantId &&
                detail.quantity == line.quantity &&
                (line.finalDispatchUnitPrice == null || detail.dispatchUnitPriceSnapshot.compareTo(line.finalDispatchUnitPrice) == 0) &&
                detail.dispatchPriceChangeReasonCode == normalize(line.priceChangeReasonCode) &&
                detail.dispatchPriceChangeReasonDetail == normalize(line.priceChangeReasonDetail)
        }
    }

    private fun validateLines(lines: List<InternalSupplyLineCommandDto>) {
        if (
            lines.isEmpty() ||
            lines.size > MAX_LINES ||
            lines.map { it.productVariantId }.toSet().size != lines.size ||
            lines.any { it.quantity <= 0 || (it.finalDispatchUnitPrice != null && (it.finalDispatchUnitPrice < BigDecimal.ZERO || it.finalDispatchUnitPrice.stripTrailingZeros().scale() > 4)) }
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun validatePriceReason(
        line: InternalSupplyLineCommandDto,
        suggested: BigDecimal,
        finalPrice: BigDecimal,
    ) {
        if (finalPrice.compareTo(suggested) == 0) return
        val code = normalize(line.priceChangeReasonCode)
            ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_PRICE_REASON_REQUIRED)
        if (code == OTHER && normalize(line.priceChangeReasonDetail) == null) {
            throw BusinessException(ErrorCode.INTERNAL_SUPPLY_PRICE_REASON_REQUIRED)
        }
    }

    private fun validateNegativeConfirmation(
        confirmed: Boolean,
        reasonCodeValue: String?,
        reasonDetail: String?,
    ) {
        val reasonCode = normalize(reasonCodeValue)
        if (
            !confirmed ||
            reasonCode == null ||
            reasonCode !in NEGATIVE_STOCK_REASON_CODES ||
            (reasonCode == OTHER && normalize(reasonDetail) == null)
        ) {
            throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NEGATIVE_CONFIRMATION_REQUIRED)
        }
    }

    private fun hasValidNegativeStockConfirmation(header: InternalSupplyHeaderEntity): Boolean =
        normalize(header.negativeStockReasonCode).let { reasonCode ->
            header.negativeStockConfirmed &&
            reasonCode in NEGATIVE_STOCK_REASON_CODES &&
            (
                reasonCode != OTHER ||
                    normalize(header.negativeStockReasonDetail) != null
                )
        }

    private fun recordNegativeStockConfirmation(
        header: InternalSupplyHeaderEntity,
        reasonCode: String,
        reasonDetail: String?,
        actor: ActorDto,
        now: Instant,
    ) {
        header.negativeStockConfirmed = true
        header.negativeStockReasonCode = reasonCode.trim()
        header.negativeStockReasonDetail = normalize(reasonDetail)
        header.negativeStockConfirmedByUserId = actor.userId
        header.negativeStockConfirmedAt = now
    }

    private fun clearNegativeStockConfirmation(header: InternalSupplyHeaderEntity) {
        header.negativeStockConfirmed = false
        header.negativeStockReasonCode = null
        header.negativeStockReasonDetail = null
        header.negativeStockConfirmedByUserId = null
        header.negativeStockConfirmedAt = null
    }

    private fun lockOwned(actor: ActorDto, supplyId: UUID): InternalSupplyHeaderEntity =
        lock(actor.tenantId, supplyId).also {
            if (it.salesRepUserId != actor.userId) throw BusinessException(ErrorCode.ACCESS_DENIED)
        }

    private fun lock(tenantId: UUID, supplyId: UUID): InternalSupplyHeaderEntity =
        headerRepository.findForUpdate(tenantId, supplyId)
            ?: throw BusinessException(ErrorCode.INTERNAL_SUPPLY_NOT_FOUND)

    private fun requireVersion(header: InternalSupplyHeaderEntity, expectedVersion: Long) {
        if (header.entityVersion != expectedVersion) {
            throw BusinessException(ErrorCode.INTERNAL_SUPPLY_VERSION_CONFLICT)
        }
    }

    private fun requireInternalSupplyRole(actor: ActorDto) {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
    }

    private fun tenant(tenantId: UUID): TenantEntity =
        tenantRepository.findByIdAndStatus(tenantId, ACTIVE)
            ?: throw BusinessException(ErrorCode.TENANT_NOT_FOUND)

    private fun config(tenant: TenantEntity) = CentralSupplyConfigDto(
        releaseMode = tenant.centralSupplyReleaseMode,
        policyVersion = tenant.centralSupplyPolicyVersion,
        changedAt = tenant.centralSupplyPolicyChangedAt,
        changeReason = tenant.centralSupplyPolicyChangeReason,
    )

    private fun details(header: InternalSupplyHeaderEntity): List<InternalSupplyDetailEntity> =
        detailRepository.findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(header.tenantId, header.id)

    private fun detailed(
        header: InternalSupplyHeaderEntity,
        supplyDetails: List<InternalSupplyDetailEntity> = details(header),
    ): InternalSupplyDto {
        val variants = productVariantRepository.findAllByTenantIdAndIdIn(
            header.tenantId,
            supplyDetails.map { it.productVariantId },
        ).associateBy { it.id }
        val products = productRepository.findAllByTenantIdAndIdIn(
            header.tenantId,
            variants.values.map { it.productId }.toSet(),
        ).associateBy { it.id }
        return mapper.toDto(header).copy(
            details = supplyDetails.map { detail ->
                val variant = variants[detail.productVariantId]
                val product = variant?.let { products[it.productId] }
                mapper.toDto(detail).copy(
                    productId = variant?.productId,
                    productCode = product?.code,
                    productName = product?.name,
                    productNameAbbr = product?.productNameAbbr,
                    variantName = variant?.displayName,
                    specification = variant?.specificationText,
                    unitCode = product?.baseUnitCode,
                )
            },
        )
    }

    private fun audit(
        actor: ActorDto,
        action: String,
        entityId: UUID,
        metadata: Map<String, String> = emptyMap(),
        idempotencyKey: String? = null,
        payloadHash: String? = null,
    ) {
        auditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action,
                entityType = "internal_supply_header",
                entityId = entityId,
                metadata = metadata,
                idempotencyKey = idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = entityId,
            ),
        )
    }

    private fun businessDate(tenant: TenantEntity): LocalDate =
        LocalDate.now(clock.withZone(ZoneId.of(tenant.timezone)))

    private fun deterministicId(value: String): UUID =
        UUID.nameUUIDFromBytes(value.toByteArray(StandardCharsets.UTF_8))

    private fun hash(value: String): String = "sha256:" + MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun joinAddress(vararg values: String?): String? = values
        .mapNotNull { normalize(it) }
        .joinToString(" ")
        .takeIf(String::isNotBlank)

    private fun normalize(value: String?): String? = value?.trim()?.takeIf(String::isNotBlank)

    private companion object {
        const val ACTIVE = "active"
        const val IMMEDIATE = "immediate"
        const val ADMIN_APPROVAL = "admin_approval"
        val RELEASE_MODES = setOf(IMMEDIATE, ADMIN_APPROVAL)
        const val DRAFT = "draft"
        const val SUBMITTED = "submitted"
        const val ADMIN_REVIEWING = "admin_reviewing"
        const val RETURNED = "returned"
        const val POSTED = "posted"
        const val REVERSED = "reversed"
        val APPROVAL_ACTIVE_STATES = setOf(SUBMITTED, ADMIN_REVIEWING, RETURNED, POSTED)
        const val OTHER = "other"
        val NEGATIVE_STOCK_REASON_CODES = setOf(
            "physical_stock_verified",
            "opening_stock_missing",
            "inbound_delay",
            OTHER,
        )
        const val MAX_LINES = 100
        const val DISPATCH_PRICE_TYPE = "dispatch"
        const val INTERNAL_SUPPLY_SOURCE = "internal_supply"
        const val TENANT_INTERNAL_RECEIVABLE = "tenant_internal_receivable"
        const val INTERNAL_SUPPLY_POSTING = "internal_supply"
        const val INTERNAL_SUPPLY_REVERSAL = "internal_supply_reversal"
        const val TENANT_PARTY = "tenant"
        const val SALES_REP_PARTY = "sales_rep"
        const val FINAL = "final"
        const val CHARGEABLE = "chargeable"
        const val ACTION_POLICY_UPDATED = "internal_supply.policy_updated"
        const val ACTION_CREATED = "internal_supply.draft_created"
        const val ACTION_DRAFT_UPDATED = "internal_supply.draft_updated"
        const val ACTION_SUBMITTED = "internal_supply.submitted"
        const val ACTION_REVIEW_STARTED = "internal_supply.review_started"
        const val ACTION_RETURNED = "internal_supply.returned"
        const val ACTION_POSTED = "internal_supply.posted"
        const val ACTION_REVERSED = "internal_supply.reversed"
        val ZERO_COST: BigDecimal = BigDecimal.ZERO.setScale(4)
    }
}
