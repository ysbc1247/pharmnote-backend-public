package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.catalog.repository.PackUnitRepository
import com.pharmacy.backend.catalog.repository.ProductFamilyRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.math.inventoryQuantity
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.purchaserequest.dto.purchaseLifecycleContext
import com.pharmacy.backend.purchaserequest.dto.AdjustPurchaseRequestPriceCommandDto
import com.pharmacy.backend.purchaserequest.dto.CreatePurchaseRequestDraftCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestActionCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineCommandDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestPriceAdjustmentDto
import com.pharmacy.backend.purchaserequest.dto.ReturnPurchaseRequestCommandDto
import com.pharmacy.backend.purchaserequest.dto.SavePurchaseRequestDraftCommandDto
import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestDetailEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestHeaderEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.mapper.PurchaseRequestEntityMapper
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestDetailRepository
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestHeaderRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PurchaseRequestService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val headerRepository: PurchaseRequestHeaderRepository,
    private val detailRepository: PurchaseRequestDetailRepository,
    private val payableAccountRepository: SupplierPayableAccountRepository,
    private val supplierRepository: SupplierRepository,
    private val supplierProductRepository: SupplierProductMappingRepository,
    private val supplierPriceRepository: SupplierProductPriceRepository,
    private val productRepository: ProductRepository,
    private val variantRepository: ProductVariantRepository,
    private val packUnitRepository: PackUnitRepository,
    private val productFamilyRepository: ProductFamilyRepository,
    private val appUserRepository: AppUserRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val mapper: PurchaseRequestEntityMapper,
    private val authorizationService: AuthorizationService,
    private val auditEventRepository: AuditEventRepository,
    private val securityAuditService: SecurityAuditService,
    private val tenantService: TenantService,
    private val clock: Clock,
    private val objectMapper: tools.jackson.databind.ObjectMapper,
) {
    @Transactional
    fun createDraft(command: CreatePurchaseRequestDraftCommandDto): PurchaseRequestDto {
        requireSalesRep(command.actor)
        val payloadHash = hash(
            listOf(command.supplierId, canonicalLines(command.lines)).joinToString("|"),
        )
        replay(command.actor, ACTION_CREATE, command.idempotencyKey, payloadHash)?.let {
            return get(command.actor, it)
        }
        val supplier = supplierRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.supplierId,
        )?.takeIf { it.active && it.status == ACTIVE && it.supplierRequestEnabled }
            ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        val requester = requireActiveUser(command.actor)
        val location = stockLocationRepository
            .findByTenantIdAndOwnerUserIdAndLocationTypeAndStatus(
                command.actor.tenantId,
                command.actor.userId,
                InventoryService.VEHICLE_LOCATION,
                ACTIVE,
            ) ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
        val now = clock.instant()
        val payable = payableAccountRepository.findByTenantIdAndSupplierIdAndResponsibleUserId(
            command.actor.tenantId,
            supplier.id,
            requester.id,
        ) ?: SupplierPayableAccountEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            supplierId = supplier.id,
            responsibleUserId = requester.id,
            currentPayableAmountCache = ZERO_AMOUNT,
            payableVersion = 0,
            active = true,
            createdAt = now,
            updatedAt = now,
        ).also(jpaInsertRepository::insert)
        val header = PurchaseRequestHeaderEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            requestNo = requestNumber(businessDate(command.actor.tenantId)),
            revisionNo = 0,
            supplierId = supplier.id,
            requesterUserId = requester.id,
            destinationStockLocationId = location.id,
            supplierPayableAccountId = payable.id,
            status = DRAFT,
            requestedTotalAmount = ZERO_AMOUNT,
            confirmedTotalAmount = null,
            requestedTotalBaseQuantity = 0,
            bonusTotalBaseQuantity = 0,
            submittedAt = null,
            lastSubmittedAt = null,
            supplierOpenedAt = null,
            returnedAt = null,
            returnReasonCode = null,
            returnMemo = null,
            completedAt = null,
            completedBySupplierUserId = null,
            postedPurchaseTransactionId = null,
            finalPurchaseStatementId = null,
            createdByUserId = requester.id,
            updatedByUserId = requester.id,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(header)
        val details = buildDetails(header, command.lines, requester.id, now)
        jpaInsertRepository.insertAll(details)
        updateTotals(header, details)
        audit(command.actor, ACTION_CREATE, header, command.idempotencyKey, payloadHash)
        headerRepository.flush()
        return toDetailedDto(header, details)
    }

    @Transactional
    fun saveDraft(command: SavePurchaseRequestDraftCommandDto): PurchaseRequestDto {
        requireSalesRep(command.actor)
        val payloadHash = hash(
            listOf(command.requestId, command.versionToken, canonicalLines(command.lines))
                .joinToString("|"),
        )
        replay(command.actor, ACTION_SAVE, command.idempotencyKey, payloadHash)?.let {
            return get(command.actor, it)
        }
        val header = lockAuthorized(command.actor, command.requestId, salesRepOnly = true)
        requireVersionAndStatus(header, command.versionToken, setOf(DRAFT))
        val now = clock.instant()
        detailRepository.deleteAllByTenantIdAndPurchaseRequestHeaderId(
            command.actor.tenantId,
            header.id,
        )
        detailRepository.flush()
        val details = buildDetails(header, command.lines, command.actor.userId, now)
        jpaInsertRepository.insertAll(details)
        updateTotals(header, details)
        header.updatedByUserId = command.actor.userId
        header.updatedAt = now
        audit(command.actor, ACTION_SAVE, header, command.idempotencyKey, payloadHash, DRAFT)
        headerRepository.flush()
        return toDetailedDto(header, details)
    }

    @Transactional
    fun submit(command: PurchaseRequestActionCommandDto): PurchaseRequestDto = transition(
        command = command,
        action = ACTION_SUBMIT,
        allowedStatuses = setOf(DRAFT),
        nextStatus = SUBMITTED,
        salesRepOnly = true,
    ) { request, now ->
        if (detailRepository.findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(
                request.tenantId,
                request.id,
            ).isEmpty()
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        request.submittedAt = request.submittedAt ?: now
        request.lastSubmittedAt = now
        request.returnedAt = null
        request.returnReasonCode = null
        request.returnMemo = null
    }

    @Transactional
    fun withdraw(command: PurchaseRequestActionCommandDto): PurchaseRequestDto = transition(
        command = command,
        action = ACTION_WITHDRAW,
        allowedStatuses = setOf(SUBMITTED),
        nextStatus = DRAFT,
        salesRepOnly = true,
    ) { _, _ -> }

    @Transactional
    fun reopen(command: PurchaseRequestActionCommandDto): PurchaseRequestDto = transition(
        command = command,
        action = ACTION_REOPEN,
        allowedStatuses = setOf(RETURNED),
        nextStatus = DRAFT,
        salesRepOnly = true,
    ) { request, _ -> request.revisionNo += 1 }

    @Transactional
    fun startSupplierReview(command: PurchaseRequestActionCommandDto): PurchaseRequestDto =
        transition(
            command = command,
            action = ACTION_REVIEW,
            allowedStatuses = setOf(SUBMITTED),
            nextStatus = SUPPLIER_REVIEWING,
            salesRepOnly = false,
        ) { request, now ->
            request.supplierOpenedAt = request.supplierOpenedAt ?: now
            val details = detailRepository
                .findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(
                    request.tenantId,
                    request.id,
                )
            updateSupplierFinalTotals(request, details)
        }

    @Transactional
    fun returnRequest(command: ReturnPurchaseRequestCommandDto): PurchaseRequestDto {
        require(command.reasonCode in RETURN_REASONS) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        require(command.reasonCode != OTHER_REASON || !command.memo.isNullOrBlank()) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (command.lineRemarks.size > 100 || command.lineRemarks.map { it.requestDetailId }.distinct().size != command.lineRemarks.size ||
            command.lineRemarks.any { it.remark.isBlank() || it.remark.length > 500 }) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        var remarksJson = "[]"
        val action = PurchaseRequestActionCommandDto(
            actor = command.actor,
            requestId = command.requestId,
            versionToken = command.versionToken,
            idempotencyKey = command.idempotencyKey,
        )
        return transition(
            command = action,
            action = ACTION_RETURN,
            allowedStatuses = setOf(SUPPLIER_REVIEWING),
            nextStatus = RETURNED,
            salesRepOnly = false,
            payloadExtra = if (command.lineRemarks.isEmpty()) listOf(command.reasonCode,command.memo.orEmpty()).joinToString("|")
                else objectMapper.writeValueAsString(listOf(command.reasonCode, normalize(command.memo),
                    command.lineRemarks.sortedBy { it.requestDetailId }.map { listOf(it.requestDetailId,it.remark.trim()) })),
            additionalMetadata = { mapOf("lifecycle.lineRemarks" to remarksJson) },
        ) { request, now ->
            remarksJson = objectMapper.writeValueAsString(returnRemarkSnapshots(request,command.lineRemarks))
            request.returnedAt = now
            request.returnReasonCode = command.reasonCode
            request.returnMemo = normalize(command.memo)
        }
    }

    @Transactional
    fun adjustPrice(command: AdjustPurchaseRequestPriceCommandDto): PurchaseRequestDto {
        val price = command.adjustedPurchaseBaseUnitPrice
        if (price <= BigDecimal.ZERO || price.stripTrailingZeros().scale() > 4 ||
            price >= BigDecimal("100000000000000") || command.idempotencyKey.isBlank() ||
            command.idempotencyKey.length > 100 || command.reasonCode.orEmpty().length > 40) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        // Authorization precedes replay; old receipts never grant access to a different actor.
        requireSupplierActor(command.actor)
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, ACTION_ADJUST, command.idempotencyKey)
        val request = lockAuthorized(command.actor, command.requestId, salesRepOnly = false)
        val payloadHash = hash(listOf(command.actor.userId, command.requestId, command.requestDetailId,
            command.versionToken, price.stripTrailingZeros().toPlainString(), normalize(command.reasonCode)).joinToString("|"))
        replay(command.actor, ACTION_ADJUST, command.idempotencyKey, payloadHash)?.let {
            return toDetailedDto(request)
        }
        requireVersionAndStatus(request, command.versionToken, setOf(SUPPLIER_REVIEWING))
        val details = detailRepository.findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(
            request.tenantId, request.id,
        )
        val line = details.singleOrNull { it.id == command.requestDetailId }
            ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_LINE_NOT_FOUND)
        val before = line.confirmedPurchaseBaseUnitPriceSnapshot
        val now = clock.instant()
        line.confirmedPurchaseBaseUnitPriceSnapshot = price
        line.confirmedPurchaseAmount = amount(line.chargeableBaseQuantity, price)
        line.signedFinalPurchaseAmount = if (line.lineAction == RETURN) line.confirmedPurchaseAmount.negate() else line.confirmedPurchaseAmount
        line.supplierPriceChangedByUserId = command.actor.userId
        line.supplierPriceChangedAt = now
        line.updatedByUserId = command.actor.userId
        line.updatedAt = now
        updateSupplierFinalTotals(request, details)
        request.updatedByUserId = command.actor.userId
        request.updatedAt = now
        val metadata = mapOf("requestId" to request.id.toString(),
            "previousPurchaseBaseUnitPrice" to before.toPlainString(),
            "adjustedPurchaseBaseUnitPrice" to price.toPlainString(),
            "reasonCode" to normalize(command.reasonCode).orEmpty())
        securityAuditService.record(SecurityAuditCommandDto(
            tenantId = command.actor.tenantId, actorUserId = command.actor.userId,
            action = ACTION_ADJUST, entityType = "purchase_request_detail", entityId = line.id,
            metadata = metadata,
        ))
        audit(command.actor, ACTION_ADJUST, request, command.idempotencyKey, payloadHash,
            request.status, metadata + ("requestDetailId" to line.id.toString()))
        headerRepository.flush()
        return toDetailedDto(request, details)
    }

    @Transactional(readOnly = true)
    fun requireHistoryAccess(actor: ActorDto, requestId: UUID) {
        findAuthorized(actor, requestId)
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, requestId: UUID): PurchaseRequestDto =
        toDetailedDto(findAuthorized(actor, requestId))

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        statuses: Set<String>,
        page: Int,
        size: Int,
    ): PageResultDto<PurchaseRequestDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val normalizedStatuses = statuses.intersect(ALL_STATUSES)
        if (statuses.isNotEmpty() && normalizedStatuses.isEmpty()) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val pageable = PageRequest.of(
            page,
            size,
            Sort.by(Sort.Direction.DESC, "updatedAt").and(Sort.by("id")),
        )
        val requests = when {
            AuthorizationService.ADMIN_ROLE in actor.roles && normalizedStatuses.isEmpty() ->
                headerRepository.findAllByTenantId(actor.tenantId, pageable)
            AuthorizationService.ADMIN_ROLE in actor.roles ->
                headerRepository.findAllByTenantIdAndStatusIn(
                    actor.tenantId,
                    normalizedStatuses,
                    pageable,
                )
            actor.role == AuthorizationService.SALES_REP_ROLE && normalizedStatuses.isEmpty() ->
                headerRepository.findAllByTenantIdAndRequesterUserId(
                    actor.tenantId,
                    actor.userId,
                    pageable,
                )
            actor.role == AuthorizationService.SALES_REP_ROLE ->
                headerRepository.findAllByTenantIdAndRequesterUserIdAndStatusIn(
                    actor.tenantId,
                    actor.userId,
                    normalizedStatuses,
                    pageable,
                )
            else -> {
                val supplierId = requireSupplierActor(actor)
                val visibleStatuses = if (normalizedStatuses.isEmpty()) {
                    SUPPLIER_VISIBLE_STATUSES
                } else {
                    normalizedStatuses.intersect(SUPPLIER_VISIBLE_STATUSES)
                }
                headerRepository.findAllByTenantIdAndSupplierIdAndStatusIn(
                    actor.tenantId,
                    supplierId,
                    visibleStatuses,
                    pageable,
                )
            }
        }
        return PageResultDto(
            items = toDetailedDtos(requests.content),
            page = requests.number,
            size = requests.size,
            totalElements = requests.totalElements,
            totalPages = requests.totalPages,
        )
    }

    private fun transition(
        command: PurchaseRequestActionCommandDto,
        action: String,
        allowedStatuses: Set<String>,
        nextStatus: String,
        salesRepOnly: Boolean,
        payloadExtra: String = "",
        additionalMetadata: () -> Map<String,String> = { emptyMap() },
        mutate: (PurchaseRequestHeaderEntity, java.time.Instant) -> Unit,
    ): PurchaseRequestDto {
        val payloadHash = hash(
            listOf(command.requestId, command.versionToken, payloadExtra).joinToString("|"),
        )
        replay(command.actor, action, command.idempotencyKey, payloadHash)?.let {
            return get(command.actor, it)
        }
        val request = lockAuthorized(command.actor, command.requestId, salesRepOnly)
        requireVersionAndStatus(request, command.versionToken, allowedStatuses)
        val now = clock.instant()
        val previousStatus = request.status
        mutate(request, now)
        request.status = nextStatus
        request.updatedByUserId = command.actor.userId
        request.updatedAt = now
        audit(command.actor, action, request, command.idempotencyKey, payloadHash, previousStatus, additionalMetadata())
        headerRepository.flush()
        return toDetailedDto(request)
    }

    private fun returnRemarkSnapshots(request: PurchaseRequestHeaderEntity,
        remarks: List<com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineRemarkCommandDto>,
    ): List<com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineRemarkSnapshotDto> {
        if (remarks.isEmpty()) return emptyList()
        val details=detailRepository.findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(request.tenantId,request.id).associateBy { it.id }
        if (remarks.any { it.requestDetailId !in details }) throw BusinessException(ErrorCode.PURCHASE_REQUEST_LINE_NOT_FOUND)
        val variants=variantRepository.findAllByTenantIdAndIdIn(request.tenantId,remarks.map { details.getValue(it.requestDetailId).productVariantId }.distinct()).associateBy { it.id }
        val products=productRepository.findAllByTenantIdAndIdIn(request.tenantId,variants.values.map { it.productId }.distinct()).associateBy { it.id }
        return remarks.map { entry ->
            val detail=details.getValue(entry.requestDetailId)
            val variant=variants[detail.productVariantId] ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val product=products[variant.productId] ?: throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
            com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineRemarkSnapshotDto(detail.id,product.id,variant.id,
                product.name,variant.displayName,detail.lineAction,entry.remark.trim())
        }
    }

    private fun buildDetails(
        header: PurchaseRequestHeaderEntity,
        commands: List<PurchaseRequestLineCommandDto>,
        actorUserId: UUID,
        now: java.time.Instant,
    ): List<PurchaseRequestDetailEntity> {
        validateLineCommands(commands)
        val tenantId = header.tenantId
        val variants = variantRepository.findAllByTenantIdAndIdIn(
            tenantId,
            commands.map { it.productVariantId },
        ).associateBy { it.id }
        val mappings = supplierProductRepository.findAllByTenantIdAndIdIn(
            tenantId,
            commands.map { it.supplierProductId },
        ).associateBy { it.id }
        val packIds = commands.flatMap {
            listOfNotNull(it.chargeablePackUnitId, it.bonusPackUnitId)
        }
        val packs = packUnitRepository.findAllByTenantIdAndIdIn(tenantId, packIds)
            .associateBy { it.id }
        val today = businessDate(tenantId)
        val prices = mappings.keys.chunked(100).flatMap {
            supplierPriceRepository.findAllEffectivePrices(tenantId, it, today)
        }.groupBy { it.supplierProductMappingId }.mapValues { (_, prices) -> prices.maxBy { it.effectiveFrom } }
        return commands.mapIndexed { index, command ->
            val variant = variants[command.productVariantId]
                ?.takeIf { it.status == ACTIVE }
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            val mapping = mappings[command.supplierProductId]
                ?.takeIf {
                    it.supplierId == header.supplierId &&
                        it.productId == variant.productId &&
                        it.active &&
                        it.status == ACTIVE
                } ?: throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
            val chargeablePack = packs[command.chargeablePackUnitId]
                ?.takeIf { it.productVariantId == variant.id && it.status == ACTIVE && it.purchaseEnabled }
                ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
            val bonusPack = command.bonusPackUnitId?.let { id ->
                packs[id]?.takeIf { it.productVariantId == variant.id && it.status == ACTIVE && it.purchaseEnabled }
                    ?: throw BusinessException(ErrorCode.PACK_UNIT_NOT_FOUND)
            }
            val price = prices[mapping.id]
            val chargeableBase = inventoryQuantity(command.chargeableQuantity.toLong() * chargeablePack.conversionQuantity)
            val purchaseLine = command.lineAction == PURCHASE
            val bonusBase = if (purchaseLine) {
                inventoryQuantity(command.bonusQuantity.toLong() * (bonusPack?.conversionQuantity ?: 0))
            } else {
                0
            }
            val requestedPrice = command.purchaseBaseUnitPrice
                ?: price?.purchaseBaseUnitPrice
                ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_PRICE_NOT_AVAILABLE)
            if (requestedPrice <= BigDecimal.ZERO) {
                throw BusinessException(ErrorCode.VALIDATION_FAILED)
            }
            val requestedAmount = amount(chargeableBase, requestedPrice)
            PurchaseRequestDetailEntity(
                id = UUID.randomUUID(),
                tenantId = tenantId,
                purchaseRequestHeaderId = header.id,
                lineNo = index + 1,
                displayOrder = index,
                supplierProductId = mapping.id,
                productVariantId = variant.id,
                chargeableProductPackUnitId = chargeablePack.id,
                chargeableUnitCodeSnapshot = chargeablePack.unitCode,
                chargeableBaseUnitsPerUnitSnapshot = chargeablePack.conversionQuantity,
                chargeableEnteredQuantity = command.chargeableQuantity,
                chargeableBaseQuantity = chargeableBase,
                bonusProductPackUnitId = if (purchaseLine) bonusPack?.id else null,
                bonusUnitCodeSnapshot = if (purchaseLine) bonusPack?.unitCode ?: bonusPack?.name else null,
                bonusBaseUnitsPerUnitSnapshot = if (purchaseLine) bonusPack?.conversionQuantity else null,
                bonusEnteredQuantity = if (purchaseLine) command.bonusQuantity else 0,
                bonusBaseQuantity = bonusBase,
                receivedBaseQuantity = if (purchaseLine) inventoryQuantity(chargeableBase.toLong() + bonusBase) else 0,
                requestedSupplierProductPriceId = price?.id,
                requestedPurchaseBaseUnitPriceSnapshot = requestedPrice,
                requestedPurchaseAmount = requestedAmount,
                confirmedPurchaseBaseUnitPriceSnapshot = requestedPrice,
                confirmedPurchaseAmount = requestedAmount,
                promotionMemo = normalize(command.promotionMemo),
                createdByUserId = actorUserId,
                updatedByUserId = actorUserId,
                createdAt = now,
                updatedAt = now,
                entityVersion = 0,
                lineAction = command.lineAction,
                signedFinalPurchaseAmount = if (purchaseLine) requestedAmount else requestedAmount.negate(),
                lineReturnReasonCode = normalize(command.returnReasonCode),
                lineReturnMemo = normalize(command.returnMemo),
            )
        }
    }

    private fun validateLineCommands(commands: List<PurchaseRequestLineCommandDto>) {
        val duplicateVariants = commands.groupingBy { it.productVariantId }.eachCount()
            .any { it.value > 1 }
        val invalid = commands.any {
            it.chargeableQuantity <= 0 ||
                it.lineAction !in LINE_ACTIONS ||
                (it.purchaseBaseUnitPrice != null && it.purchaseBaseUnitPrice <= BigDecimal.ZERO) ||
                it.bonusQuantity != 0 ||
                it.bonusPackUnitId != null ||
                (it.lineAction == RETURN && (
                    it.returnReasonCode.isNullOrBlank()
                    )) ||
                (it.lineAction == PURCHASE && (
                    it.returnReasonCode != null || it.returnMemo != null
                    ))
        }
        val hasPurchase = commands.any { it.lineAction == PURCHASE }
        if (commands.isEmpty() || commands.size > MAX_LINES || duplicateVariants || invalid || !hasPurchase) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun updateTotals(
        header: PurchaseRequestHeaderEntity,
        details: List<PurchaseRequestDetailEntity>,
    ) {
        val gross = details.filter { it.lineAction == PURCHASE }
            .fold(ZERO_AMOUNT) { total, line -> total + line.requestedPurchaseAmount }
        val returns = details.filter { it.lineAction == RETURN }
            .fold(ZERO_AMOUNT) { total, line -> total + line.requestedPurchaseAmount }
        val net = gross - returns
        if (net < ZERO_AMOUNT) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        header.requestedGrossPurchaseAmount = gross
        header.requestedReturnAmount = returns
        header.requestedTotalAmount = net
        header.confirmedTotalAmount = null
        header.supplierFinalGrossPurchaseAmount = null
        header.supplierFinalReturnAmount = null
        header.requestedTotalBaseQuantity = details.filter { it.lineAction == PURCHASE }
            .sumOf { it.chargeableBaseQuantity }
        header.requestedReturnBaseQuantity = details.filter { it.lineAction == RETURN }
            .sumOf { it.chargeableBaseQuantity }
        header.bonusTotalBaseQuantity = details.filter { it.lineAction == PURCHASE }
            .sumOf { it.bonusBaseQuantity }
    }

    private fun updateSupplierFinalTotals(
        header: PurchaseRequestHeaderEntity,
        details: List<PurchaseRequestDetailEntity>,
    ) {
        val gross = details.filter { it.lineAction == PURCHASE }
            .fold(ZERO_AMOUNT) { total, line -> total + line.confirmedPurchaseAmount }
        val returns = details.filter { it.lineAction == RETURN }
            .fold(ZERO_AMOUNT) { total, line -> total + line.confirmedPurchaseAmount }
        val net = gross - returns
        if (net < ZERO_AMOUNT) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        header.supplierFinalGrossPurchaseAmount = gross
        header.supplierFinalReturnAmount = returns
        header.confirmedTotalAmount = net
    }

    private fun findAuthorized(actor: ActorDto, requestId: UUID): PurchaseRequestHeaderEntity {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val request = headerRepository.findByTenantIdAndId(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_NOT_FOUND)
        requireScope(actor, request, salesRepOnly = null)
        return request
    }

    private fun lockAuthorized(
        actor: ActorDto,
        requestId: UUID,
        salesRepOnly: Boolean,
    ): PurchaseRequestHeaderEntity {
        val request = headerRepository.findForUpdate(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.PURCHASE_REQUEST_NOT_FOUND)
        requireScope(actor, request, salesRepOnly)
        return request
    }

    private fun requireScope(
        actor: ActorDto,
        request: PurchaseRequestHeaderEntity,
        salesRepOnly: Boolean?,
    ) {
        if (AuthorizationService.ADMIN_ROLE in actor.roles && salesRepOnly == null) return
        when (salesRepOnly ?: (actor.role == AuthorizationService.SALES_REP_ROLE)) {
            true -> {
                requireSalesRep(actor)
                if (request.requesterUserId != actor.userId) {
                    throw BusinessException(ErrorCode.ACCESS_DENIED)
                }
            }
            false -> if (request.supplierId != requireSupplierActor(actor)) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            } else if (salesRepOnly == null && request.status !in SUPPLIER_VISIBLE_STATUSES) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
        }
    }

    private fun requireSalesRep(actor: ActorDto) {
        authorizationService.requireAnyRole(actor, AuthorizationService.SALES_REP_ROLE)
        requireActiveUser(actor)
    }

    private fun requireActiveUser(actor: ActorDto) = appUserRepository
        .findByTenantIdAndId(actor.tenantId, actor.userId)
        ?.takeIf { it.status == ACTIVE && it.role in actor.roles }
        ?: throw BusinessException(ErrorCode.ACCESS_DENIED)

    private fun requireSupplierActor(actor: ActorDto): UUID {
        authorizationService.requireAnyRole(actor, AuthorizationService.SUPPLIER_ROLE)
        val user = requireActiveUser(actor)
        return user.supplierId
            ?: supplierRepository.findByTenantIdAndSupplierUserId(actor.tenantId, actor.userId)?.id
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
    }

    private fun requireVersionAndStatus(
        request: PurchaseRequestHeaderEntity,
        version: Long,
        statuses: Set<String>,
    ) {
        if (request.entityVersion != version) {
            throw BusinessException(ErrorCode.PURCHASE_REQUEST_VERSION_CONFLICT)
        }
        if (request.status !in statuses) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun toDetailedDto(
        header: PurchaseRequestHeaderEntity,
        suppliedDetails: List<PurchaseRequestDetailEntity>? = null,
    ): PurchaseRequestDto = toDetailedDtos(listOf(header), suppliedDetails).single()

    private fun toDetailedDtos(
        headers: List<PurchaseRequestHeaderEntity>,
        suppliedDetails: List<PurchaseRequestDetailEntity>? = null,
    ): List<PurchaseRequestDto> {
        if (headers.isEmpty()) return emptyList()
        val tenantId = headers.first().tenantId
        val allDetails = suppliedDetails ?: headers.map { it.id }.chunked(100).flatMap {
            detailRepository.findAllByTenantIdAndPurchaseRequestHeaderIdInOrderByPurchaseRequestHeaderIdAscDisplayOrderAscLineNoAsc(tenantId, it)
        }
        val detailsByHeader = allDetails.groupBy { it.purchaseRequestHeaderId }
        val variants = allDetails.map { it.productVariantId }.distinct().chunked(100).flatMap {
            variantRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val products = variants.values.map { it.productId }.distinct().chunked(100).flatMap {
            productRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val families = products.values.mapNotNull { it.productFamilyId }.distinct().chunked(100).flatMap {
            productFamilyRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val packs = allDetails.flatMap {
            listOfNotNull(it.chargeableProductPackUnitId, it.bonusProductPackUnitId)
        }.distinct().chunked(100).flatMap {
            packUnitRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val suppliers = headers.map { it.supplierId }.distinct().chunked(100).flatMap {
            supplierRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val requesters = headers.map { it.requesterUserId }.distinct().chunked(100).flatMap {
            appUserRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val locations = headers.map { it.destinationStockLocationId }.distinct().chunked(100).flatMap {
            stockLocationRepository.findAllByTenantIdAndIdIn(tenantId, it)
        }.associateBy { it.id }
        val adjustmentEventsByDetailId = allDetails.map { it.id }.chunked(100).flatMap {
            auditEventRepository.findAllByTenantIdAndActionAndEntityTypeAndEntityIdInOrderByOccurredAtDesc(
                tenantId, ACTION_ADJUST, "purchase_request_detail", it,
            )
        }.groupBy { it.entityId }.mapValues { (_, events) -> events.sortedBy { it.occurredAt } }
        return headers.map { header ->
            val details = detailsByHeader[header.id].orEmpty()
            val supplier = suppliers[header.supplierId]
            val requester = requesters[header.requesterUserId]
            val location = locations[header.destinationStockLocationId]
            val lineDtos = details.map { detail ->
                val variant = variants[detail.productVariantId]
                val product = variant?.productId?.let(products::get)
                val family = product?.productFamilyId?.let(families::get)
                val dto = mapper.toDto(detail)
                val originalPrice = adjustmentEventsByDetailId[detail.id]
                    ?.firstOrNull()
                    ?.metadata
                    ?.get("previousPurchaseBaseUnitPrice")
                    ?.toBigDecimalOrNull()
                    ?: dto.requestedPurchaseBaseUnitPriceSnapshot
                dto.copy(
                    productId = product?.id,
                    productCode = product?.code,
                    productName = product?.name,
                    productFamilyId = family?.id,
                    productFamilyName = family?.name,
                    productVariantName = variant?.displayName,
                    productVariantSpecification = variant?.specificationText,
                    chargeablePackUnitName = packs[detail.chargeableProductPackUnitId]?.name,
                    bonusPackUnitName = detail.bonusProductPackUnitId?.let(packs::get)?.name,
                    requestedPurchaseBaseUnitPriceSnapshot = originalPrice,
                    requestedPurchaseAmount = amount(detail.chargeableBaseQuantity, originalPrice),
                )
            }
            val priceAdjustments = details.flatMap { detail ->
                val events = adjustmentEventsByDetailId[detail.id].orEmpty()
                events.mapIndexedNotNull { index, event ->
                    val previousPrice = event.metadata["previousPurchaseBaseUnitPrice"]
                        ?.toBigDecimalOrNull()
                        ?: return@mapIndexedNotNull null
                    val adjustedPrice = event.metadata["adjustedPurchaseBaseUnitPrice"]
                        ?.toBigDecimalOrNull()
                        ?: return@mapIndexedNotNull null
                    PurchaseRequestPriceAdjustmentDto(
                        id = event.id,
                        purchaseRequestDetailId = detail.id,
                        adjustmentSequenceNo = index + 1,
                        previousPurchaseBaseUnitPrice = previousPrice,
                        adjustedPurchaseBaseUnitPrice = adjustedPrice,
                        adjustmentReasonCode = event.metadata["reasonCode"],
                        appliedToRequest = index == events.lastIndex,
                        supplierProductPriceId = event.metadata["supplierProductPriceId"]
                            ?.let(UUID::fromString) ?: detail.requestedSupplierProductPriceId,
                        adjustedAt = event.occurredAt,
                    )
                }
            }.sortedBy(PurchaseRequestPriceAdjustmentDto::adjustedAt)
            mapper.toDto(header).copy(
                supplierName = supplier?.name,
                requesterName = requester?.displayName,
                destinationStockLocationName = location?.name,
                lines = lineDtos,
                priceAdjustments = priceAdjustments,
                linePage = 0,
                lineSize = lineDtos.size,
                lineTotalElements = lineDtos.size.toLong(),
                lineTotalPages = if (lineDtos.isEmpty()) 0 else 1,
            )
        }
    }

    private fun replay(
        actor: ActorDto,
        action: String,
        idempotencyKey: String,
        payloadHash: String,
    ): UUID? = auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
        actor.tenantId,
        action,
        idempotencyKey,
    )?.let { event ->
        if (event.payloadHash != payloadHash || event.resultReferenceId == null) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
        event.resultReferenceId
    }

    private fun audit(
        actor: ActorDto,
        action: String,
        request: PurchaseRequestHeaderEntity,
        idempotencyKey: String,
        payloadHash: String,
        fromStatus: String? = null,
        additionalMetadata: Map<String,String> = emptyMap(),
    ) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action,
                entityType = "purchase_request_header",
                entityId = request.id,
                idempotencyKey = idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = request.id,
                metadata = purchaseLifecycleContext(request.revisionNo, fromStatus, request.status,
                    request.returnReasonCode.takeIf { action == ACTION_RETURN },
                    request.returnMemo.takeIf { action == ACTION_RETURN }) + additionalMetadata,
            ),
        )
    }

    private fun amount(quantity: Int, price: BigDecimal): BigDecimal =
        price.multiply(quantity.toBigDecimal()).setScale(0, RoundingMode.HALF_UP)

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun requestNumber(date: LocalDate): String =
        "PR-${date.format(DateTimeFormatter.BASIC_ISO_DATE)}-${UUID.randomUUID().toString().take(8).uppercase()}"

    private fun normalize(value: String?): String? = value?.trim()?.takeIf(String::isNotBlank)

    private fun canonicalLines(lines: List<PurchaseRequestLineCommandDto>): String =
        lines.joinToString(";") {
            listOf(
                it.supplierProductId,
                it.productVariantId,
                it.chargeablePackUnitId,
                it.chargeableQuantity,
                it.bonusPackUnitId,
                it.bonusQuantity,
                normalize(it.promotionMemo),
                it.lineAction,
                it.purchaseBaseUnitPrice,
                normalize(it.returnReasonCode),
                normalize(it.returnMemo),
            ).joinToString(",")
        }

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private companion object {
        val ZERO_AMOUNT: BigDecimal = BigDecimal.ZERO.setScale(0)
        const val MAX_LINES = 100
        const val ACTIVE = "active"
        const val DRAFT = "draft"
        const val SUBMITTED = "submitted"
        const val SUPPLIER_REVIEWING = "supplier_reviewing"
        const val RETURNED = "returned"
        const val COMPLETED = "completed"
        const val CANCELLED = "cancelled"
        const val PURCHASE = "purchase"
        const val RETURN = "return"
        val LINE_ACTIONS = setOf(PURCHASE, RETURN)
        val ALL_STATUSES = setOf(
            DRAFT,
            SUBMITTED,
            SUPPLIER_REVIEWING,
            RETURNED,
            COMPLETED,
            CANCELLED,
        )
        val SUPPLIER_VISIBLE_STATUSES = setOf(
            SUBMITTED,
            SUPPLIER_REVIEWING,
            RETURNED,
            COMPLETED,
        )
        val RETURN_REASONS = setOf(
            "price_mismatch",
            "stock_unavailable",
            "minimum_order_not_met",
            "delivery_schedule_issue",
            "product_unavailable",
            "return_confirmation_required",
            "request_confirmation",
            "other",
        )
        const val OTHER_REASON = "other"
        val ACTION_CREATE = BusinessAuditAction.PURCHASE_REQUEST_DRAFT_CREATED.code
        val ACTION_SAVE = BusinessAuditAction.PURCHASE_REQUEST_DRAFT_SAVED.code
        val ACTION_SUBMIT = BusinessAuditAction.PURCHASE_REQUEST_SUBMITTED.code
        val ACTION_WITHDRAW = BusinessAuditAction.PURCHASE_REQUEST_WITHDRAWN.code
        val ACTION_REOPEN = BusinessAuditAction.PURCHASE_REQUEST_REOPENED.code
        val ACTION_REVIEW = BusinessAuditAction.PURCHASE_REQUEST_REVIEW_STARTED.code
        val ACTION_RETURN = BusinessAuditAction.PURCHASE_REQUEST_RETURNED.code
        val ACTION_ADJUST = BusinessAuditAction.PURCHASE_REQUEST_PRICE_ADJUSTED.code
    }
}
