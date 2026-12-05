package com.pharmacy.backend.courier.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.account.service.RecommendedSalePriceService
import com.pharmacy.backend.audit.entity.AuditEventEntity
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.repository.ProductVariantRepository
import com.pharmacy.backend.catalog.repository.ProductRepository
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.courier.dto.CourierRequestDetailDto
import com.pharmacy.backend.courier.dto.AdminCourierListQueryDto
import com.pharmacy.backend.courier.dto.CourierRequestDto
import com.pharmacy.backend.courier.dto.CourierStatementDto
import com.pharmacy.backend.courier.dto.CourierStatementLineDto
import com.pharmacy.backend.courier.dto.CourierUnshippedLineDto
import com.pharmacy.backend.courier.dto.CancelCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.CreateCourierRequestCommandDto
import com.pharmacy.backend.courier.dto.UpdateCourierRequestCommandDto
import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity
import com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity
import com.pharmacy.backend.courier.mapper.CourierEntityMapper
import com.pharmacy.backend.courier.repository.CourierRequestDetailRepository
import com.pharmacy.backend.courier.repository.CourierRequestHeaderRepository
import com.pharmacy.backend.courier.repository.CourierShipmentDetailRepository
import com.pharmacy.backend.courier.repository.CourierShipmentHeaderRepository
import com.pharmacy.backend.inventory.repository.StockLocationRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.supplier.repository.SupplierProductMappingRepository
import com.pharmacy.backend.supplier.repository.SupplierProductPriceRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import com.pharmacy.backend.tenant.service.TenantService
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CourierRequestService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: AccountRepository,
    private val appUserRepository: AppUserRepository,
    private val supplierRepository: SupplierRepository,
    private val supplierProductMappingRepository: SupplierProductMappingRepository,
    private val supplierProductPriceRepository: SupplierProductPriceRepository,
    private val productRepository: ProductRepository,
    private val productVariantRepository: ProductVariantRepository,
    private val stockLocationRepository: StockLocationRepository,
    private val courierRequestHeaderRepository: CourierRequestHeaderRepository,
    private val courierRequestDetailRepository: CourierRequestDetailRepository,
    private val courierShipmentHeaderRepository: CourierShipmentHeaderRepository,
    private val courierShipmentDetailRepository: CourierShipmentDetailRepository,
    private val courierEntityMapper: CourierEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val auditEventRepository: AuditEventRepository,
    private val recommendedSalePriceService: RecommendedSalePriceService,
    private val tenantService: TenantService,
    private val clock: Clock,
    private val orderExecutionService: com.pharmacy.backend.order.service.OrderExecutionService,
    private val adminCourierReadRepository: com.pharmacy.backend.courier.repository.AdminCourierReadRepository,
) {

    @Transactional
    fun create(command: CreateCourierRequestCommandDto): CourierRequestDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.SALES_REP_ROLE,
        )
        validate(command)
        val account = accountRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.accountId,
        ) ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(command.actor, account.ownerUserId)
        validateFulfillment(command)
        courierRequestHeaderRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (!matches(existing, command)) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toDetailedDto(command.actor, existing)
        }
        val delivery = com.pharmacy.backend.account.service.EffectiveAccountDelivery.resolve(account).requireComplete()
        validateFulfillmentLines(
            tenantId = command.actor.tenantId,
            sourceType = command.fulfillmentSourceType,
            supplierId = command.supplierId,
            lines = command.lines,
        )
        val priceSnapshots = resolvePriceSnapshots(
            actor = command.actor,
            accountId = command.accountId,
            lines = command.lines,
        )
        val now = clock.instant()
        val requestId = UUID.randomUUID()
        val header = CourierRequestHeaderEntity(
            id = requestId,
            tenantId = command.actor.tenantId,
            accountId = command.accountId,
            salesRepUserId = command.actor.userId,
            supplierId = command.supplierId,
            status = REQUESTED,
            recipientNameSnapshot = delivery.recipientName!!,
            phoneSnapshot = delivery.phone!!,
            addressLine1Snapshot = delivery.addressLine1!!,
            addressLine2Snapshot = delivery.addressLine2,
            postalCodeSnapshot = delivery.postalCode,
            courierRequestNo = requestNumber(businessDate(command.actor.tenantId), requestId),
            fulfillmentSourceType = command.fulfillmentSourceType,
            fulfillmentStockLocationId = command.fulfillmentStockLocationId,
            requestedAt = now,
            completedAt = null,
            note = normalize(command.note),
            idempotencyKey = command.idempotencyKey,
            createdByUserId = command.actor.userId,
            updatedByUserId = command.actor.userId,
            createdAt = now,
            updatedAt = now,
            entityVersion = 0,
        )
        jpaInsertRepository.insert(header)
        val details = command.lines.map { line ->
            val price = priceSnapshots.getValue(line.productVariantId)
            CourierRequestDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                courierRequestId = header.id,
                productVariantId = line.productVariantId,
                supplierProductMappingId = line.supplierProductMappingId,
                sourceOrderRequestId = line.sourceOrderRequestId,
                requestedQuantity = line.requestedQuantity,
                shippedQuantity = 0,
                shortageQuantity = 0,
                saleUnitPriceSnapshot = line.saleUnitPrice,
                purchaseUnitPriceSnapshot = null,
                status = PENDING,
                recommendedSalePrice = price.recommendedPrice,
                recommendedPriceSourceType = price.sourceType,
                recommendedPriceSourceId = price.sourceId,
                priceChangeReason = price.priceChangeReason,
                recommendedPriceReferenceDate = price.referenceDate,
                priceOverriddenByUserId = command.actor.userId.takeIf { line.saleUnitPrice.compareTo(price.recommendedPrice) != 0 },
                priceOverriddenAt = now.takeIf { line.saleUnitPrice.compareTo(price.recommendedPrice) != 0 },
                active = true,
                createdAt = now,
                updatedAt = now,
                entityVersion = 0,
            ).also(jpaInsertRepository::insert)
        }
        orderExecutionService.reserve(command.actor, command.accountId, details)
        details.forEach { auditPriceOverride(command.actor, it, null) }
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.COURIER_REQUEST_CREATED.code,
                entityType = "courier_request_header",
                entityId = header.id,
            ),
        )
        return enrich(
            command.actor,
            listOf(header),
            mapOf(header.id to details),
        ).single()
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
        accountId: UUID? = null,
    ): PageResultDto<CourierRequestDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.DESC, "requestedAt", "id"),
        )
        val supplierId = if (actor.role == AuthorizationService.SUPPLIER_ROLE) {
            supplierRepository.findByTenantIdAndSupplierUserId(actor.tenantId, actor.userId)?.id
                ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
        } else null
        val page = courierRequestHeaderRepository.findScopedPage(
            actor.tenantId,
            actor.userId.takeIf { actor.role == AuthorizationService.SALES_REP_ROLE },
            supplierId,
            accountId,
            pageable,
        )
        val detailsByRequestId = if (page.isEmpty) {
            emptyMap()
        } else {
            courierRequestDetailRepository
                .findAllByTenantIdAndCourierRequestIdInAndActiveTrueOrderByCourierRequestIdAscCreatedAtAsc(
                    actor.tenantId,
                    page.content.map(CourierRequestHeaderEntity::id),
                )
                .groupBy(CourierRequestDetailEntity::courierRequestId)
        }
        return PageResultDto(
            items = enrich(actor, page.content, detailsByRequestId),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, requestId: UUID): CourierRequestDto {
        val request = courierRequestHeaderRepository.findByTenantIdAndId(
            actor.tenantId,
            requestId,
        ) ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizeRead(actor, request)
        return toDetailedDto(actor, request)
    }

    @Transactional(readOnly = true)
    fun listAdminCentral(
        actor: ActorDto,
        query: AdminCourierListQueryDto,
    ): PageResultDto<CourierRequestDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        if (query.requestedFrom != null && query.requestedTo != null && query.requestedFrom > query.requestedTo) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val zone = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val requestedFrom = query.requestedFrom?.atStartOfDay(zone)?.toInstant() ?: MIN_REQUESTED_AT
        val requestedToExclusive = query.requestedTo?.plusDays(1)?.atStartOfDay(zone)?.toInstant()
            ?: MAX_REQUESTED_AT
        val page = adminCourierReadRepository.listIds(actor.tenantId, query, requestedFrom, requestedToExclusive)
        val headers = if (page.items.isEmpty()) emptyMap() else courierRequestHeaderRepository
            .findAllByTenantIdAndIdIn(actor.tenantId, page.items).associateBy { it.id }
        val requests = page.items.mapNotNull(headers::get)
        val details = if (requests.isEmpty()) emptyMap() else courierRequestDetailRepository
            .findAllByTenantIdAndCourierRequestIdInAndActiveTrueOrderByCourierRequestIdAscCreatedAtAsc(actor.tenantId, page.items)
            .groupBy { it.courierRequestId }
        val shortages = adminCourierReadRepository.shortageCounts(actor.tenantId, page.items)
        return PageResultDto(enrich(actor, requests, details).map { it.copy(currentStockShortageVariantCount = shortages[it.id] ?: 0) },
            page.page, page.size, page.totalElements, page.totalPages)
    }

    @Transactional(readOnly = true)
    fun adminOverview(actor: ActorDto): com.pharmacy.backend.courier.dto.AdminCourierOverviewDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val zone = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val date = LocalDate.now(clock.withZone(zone))
        return adminCourierReadRepository.overview(actor.tenantId, date, date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())
    }

    @Transactional(readOnly = true)
    fun getAdminCentral(actor: ActorDto, requestId: UUID): CourierRequestDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val request = courierRequestHeaderRepository.findByTenantIdAndId(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        if (request.fulfillmentSourceType != TENANT_CENTRAL) {
            throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        }
        val availability = adminCourierReadRepository.stockAvailability(actor.tenantId, request.id)
        val evaluated = availability.isNotEmpty() && availability.all { it.currentStockQuantity != null }
        return toDetailedDto(actor, request).copy(
            currentStockShortageVariantCount = when {
                request.status !in setOf(REQUESTED, IN_REVIEW, REVISION_REQUESTED) -> 0
                evaluated -> availability.count { (it.shortageQuantity ?: 0) > 0 }
                else -> null
            },
            currentStockAvailability = availability.takeIf { it.isNotEmpty() },
        )
    }

    @Transactional
    fun update(command: UpdateCourierRequestCommandDto): CourierRequestDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        validateLines(command.lines)
        val request = courierRequestHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.courierRequestId,
        ) ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        if (
            command.actor.roles.contains(AuthorizationService.ADMIN_ROLE) &&
            request.fulfillmentSourceType == TENANT_CENTRAL
        ) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        authorizationService.requireOwnerOrAdmin(command.actor, request.salesRepUserId)
        if (request.status !in setOf(REQUESTED, REVISION_REQUESTED)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        validateFulfillmentLines(
            tenantId = command.actor.tenantId,
            sourceType = request.fulfillmentSourceType,
            supplierId = request.supplierId,
            lines = command.lines,
        )
        val priceSnapshots = resolvePriceSnapshots(
            actor = command.actor,
            accountId = request.accountId,
            lines = command.lines,
        )
        val existingDetails = courierRequestDetailRepository
            .findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
                command.actor.tenantId,
                request.id,
            )
        orderExecutionService.releaseCourier(command.actor.tenantId, existingDetails)
        existingDetails.filter { it.sourceOrderRequestId != null }.forEach { it.active = false; it.status = CANCELLED; it.updatedAt = clock.instant() }
        courierRequestDetailRepository.deleteAllInBatch(existingDetails.filter { it.sourceOrderRequestId == null })
        val now = clock.instant()
        val details = command.lines.map { line ->
            val price = priceSnapshots.getValue(line.productVariantId)
            CourierRequestDetailEntity(
                id = UUID.randomUUID(),
                tenantId = command.actor.tenantId,
                courierRequestId = request.id,
                productVariantId = line.productVariantId,
                supplierProductMappingId = line.supplierProductMappingId,
                sourceOrderRequestId = line.sourceOrderRequestId,
                requestedQuantity = line.requestedQuantity,
                shippedQuantity = 0,
                shortageQuantity = 0,
                saleUnitPriceSnapshot = line.saleUnitPrice,
                purchaseUnitPriceSnapshot = null,
                status = PENDING,
                recommendedSalePrice = price.recommendedPrice,
                recommendedPriceSourceType = price.sourceType,
                recommendedPriceSourceId = price.sourceId,
                priceChangeReason = price.priceChangeReason,
                recommendedPriceReferenceDate = price.referenceDate,
                priceOverriddenByUserId = command.actor.userId.takeIf { line.saleUnitPrice.compareTo(price.recommendedPrice) != 0 },
                priceOverriddenAt = now.takeIf { line.saleUnitPrice.compareTo(price.recommendedPrice) != 0 },
                active = true,
                createdAt = now,
                updatedAt = now,
                entityVersion = 0,
            ).also(jpaInsertRepository::insert)
        }
        orderExecutionService.reserve(command.actor, request.accountId, details)
        val beforeByVariant = existingDetails.associateBy { it.productVariantId }
        details.forEach { auditPriceOverride(command.actor, it, beforeByVariant[it.productVariantId]?.saleUnitPriceSnapshot) }
        request.note = normalize(command.note)
        request.status = REQUESTED
        request.updatedByUserId = command.actor.userId
        request.updatedAt = now
        audit(command.actor, BusinessAuditAction.COURIER_REQUEST_UPDATED, request.id)
        return enrich(command.actor, listOf(request), mapOf(request.id to details)).single()
    }

    @Transactional
    fun cancel(command: CancelCourierRequestCommandDto): CourierRequestDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val request = courierRequestHeaderRepository.findForUpdate(
            command.actor.tenantId,
            command.courierRequestId,
        ) ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(command.actor, request.salesRepUserId)
        if (request.status == CANCELLED) {
            return toDetailedDto(command.actor, request)
        }
        if (request.status != REQUESTED) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        val reason = command.reason.trim()
        if (reason.isBlank()) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        request.status = CANCELLED
        request.note = listOfNotNull(request.note, "취소 사유: $reason").joinToString("\n")
        request.updatedByUserId = command.actor.userId
        request.updatedAt = now
        val details = courierRequestDetailRepository
            .findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
                command.actor.tenantId,
                request.id,
            )
        details.forEach {
            it.status = CANCELLED
            it.updatedAt = now
        }
        orderExecutionService.releaseCourier(command.actor.tenantId, details)
        audit(command.actor, BusinessAuditAction.COURIER_REQUEST_CANCELLED, request.id)
        return enrich(command.actor, listOf(request), mapOf(request.id to details)).single()
    }

    @Transactional
    fun startSupplierReview(actor: ActorDto, requestId: UUID): CourierRequestDto {
        val request = courierRequestHeaderRepository.findForUpdate(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizeSupplier(actor, request)
        if (request.status == IN_REVIEW) return toDetailedDto(actor, request)
        if (request.status != REQUESTED) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val now = clock.instant()
        request.status = IN_REVIEW
        request.updatedByUserId = actor.userId
        request.updatedAt = now
        return toDetailedDto(actor, request)
    }

    @Transactional
    fun startCentralReview(actor: ActorDto, requestId: UUID): CourierRequestDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val request = courierRequestHeaderRepository.findForUpdate(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        if (request.fulfillmentSourceType != TENANT_CENTRAL) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        if (request.status == IN_REVIEW) return toDetailedDto(actor, request)
        if (request.status != REQUESTED) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val now = clock.instant()
        request.status = IN_REVIEW
        request.updatedByUserId = actor.userId
        request.updatedAt = now
        return toDetailedDto(actor, request)
    }

    @Transactional
    fun requestRevision(actor: ActorDto, requestId: UUID, reason: String): CourierRequestDto {
        val request = courierRequestHeaderRepository.findForUpdate(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizeSupplier(actor, request)
        if (request.status == REVISION_REQUESTED) return toDetailedDto(actor, request)
        if (request.status !in setOf(REQUESTED, IN_REVIEW) || reason.isBlank()) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        request.status = REVISION_REQUESTED
        request.note = listOfNotNull(request.note, "수정 요청 사유: ${reason.trim()}").joinToString("\n")
        request.updatedByUserId = actor.userId
        request.updatedAt = now
        courierRequestDetailRepository.findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
            actor.tenantId,
            request.id,
        ).forEach { detail ->
            detail.status = PENDING
            detail.supplierLineMemo = reason.trim()
            detail.updatedAt = now
        }
        return toDetailedDto(actor, request)
    }

    @Transactional
    fun requestCentralRevision(actor: ActorDto, requestId: UUID, reason: String): CourierRequestDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val request = courierRequestHeaderRepository.findForUpdate(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        if (request.fulfillmentSourceType != TENANT_CENTRAL) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return markRevisionRequested(actor, request, reason)
    }

    @Transactional
    fun adjustPurchasePrice(
        actor: ActorDto,
        requestId: UUID,
        detailId: UUID,
        adjustedPrice: BigDecimal,
        reason: String,
        idempotencyKey: String,
    ): CourierRequestDto {
        val request = courierRequestHeaderRepository.findForUpdate(actor.tenantId, requestId)
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizeSupplier(actor, request)
        if (
            request.status !in setOf(REQUESTED, IN_REVIEW) ||
            adjustedPrice <= BigDecimal.ZERO ||
            reason.isBlank()
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val detail = courierRequestDetailRepository.findByTenantIdAndId(actor.tenantId, detailId)
            ?.takeIf { it.courierRequestId == request.id && it.active }
            ?: throw BusinessException(ErrorCode.COURIER_REQUEST_LINE_NOT_FOUND)
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = COURIER_PRICE_ADJUSTED,
                entityType = "courier_request_detail",
                entityId = detail.id,
                idempotencyKey = idempotencyKey,
                metadata = mapOf(
                    "adjustedPurchaseBaseUnitPrice" to adjustedPrice.toPlainString(),
                    "reason" to reason.trim(),
                    "scope" to "current_request_only",
                ),
            ),
        )
        request.status = IN_REVIEW
        request.updatedByUserId = actor.userId
        request.updatedAt = clock.instant()
        return toDetailedDto(actor, request)
    }

    @Transactional(readOnly = true)
    fun unshipped(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<CourierUnshippedLineDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val pageable = PageRequest.of(
            query.page,
            query.size,
            Sort.by(Sort.Direction.DESC, "updatedAt", "id"),
        )
        val page = when (actor.role) {
            AuthorizationService.ADMIN_ROLE ->
                courierRequestDetailRepository.findUnshippedForAdmin(actor.tenantId, pageable)
            AuthorizationService.SALES_REP_ROLE ->
                courierRequestDetailRepository.findUnshippedForSalesRep(
                    actor.tenantId,
                    actor.userId,
                    pageable,
                )
            AuthorizationService.SUPPLIER_ROLE -> {
                val supplier = supplierRepository.findByTenantIdAndSupplierUserId(
                    actor.tenantId,
                    actor.userId,
                ) ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
                courierRequestDetailRepository.findUnshippedForSupplier(
                    actor.tenantId,
                    supplier.id,
                    pageable,
                )
            }
            else -> throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        val requestsById = courierRequestHeaderRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            page.content.map(CourierRequestDetailEntity::courierRequestId),
        ).associateBy(CourierRequestHeaderEntity::id)
        return PageResultDto(
            items = page.content.map { detail ->
                val request = requestsById.getValue(detail.courierRequestId)
                CourierUnshippedLineDto(
                    courierRequestId = request.id,
                    courierRequestDetailId = detail.id,
                    accountId = request.accountId,
                    supplierId = request.supplierId,
                    productVariantId = detail.productVariantId,
                    requestedQuantity = detail.requestedQuantity,
                    shippedQuantity = detail.shippedQuantity,
                    shortageQuantity = detail.shortageQuantity,
                    requestedAt = request.requestedAt,
                    completedAt = request.completedAt,
                )
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun statement(actor: ActorDto, requestId: UUID): CourierStatementDto {
        val request = courierRequestHeaderRepository.findByTenantIdAndId(
            actor.tenantId,
            requestId,
        ) ?: throw BusinessException(ErrorCode.COURIER_REQUEST_NOT_FOUND)
        authorizeRead(actor, request)
        val shipment = courierShipmentHeaderRepository.findByTenantIdAndCourierRequestId(
            actor.tenantId,
            requestId,
        ) ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val shippedLines = courierShipmentDetailRepository
            .findAllByTenantIdAndCourierShipmentIdOrderByCreatedAt(actor.tenantId, shipment.id)
            .filter { it.shippedQuantity > 0 }
            .map {
                CourierStatementLineDto(
                    productVariantId = it.productVariantId,
                    shippedQuantity = it.shippedQuantity,
                    saleUnitPrice = it.saleUnitPriceSnapshot,
                )
            }
        return CourierStatementDto(
            courierRequestId = request.id,
            courierShipmentId = shipment.id,
            supplierStatementNumber = shipment.supplierStatementNumber,
            completedAt = shipment.completedAt,
            recipientName = request.recipientNameSnapshot,
            phone = request.phoneSnapshot,
            addressLine1 = request.addressLine1Snapshot,
            addressLine2 = request.addressLine2Snapshot,
            postalCode = request.postalCodeSnapshot,
            lines = shippedLines,
        )
    }

    private fun authorizeRead(
        actor: ActorDto,
        request: CourierRequestHeaderEntity,
    ) {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        val allowed = when (actor.role) {
            AuthorizationService.ADMIN_ROLE -> true
            AuthorizationService.SALES_REP_ROLE ->
                request.salesRepUserId == actor.userId
            AuthorizationService.SUPPLIER_ROLE ->
                supplierRepository.findByTenantIdAndSupplierUserId(
                    actor.tenantId,
                    actor.userId,
                )?.id == request.supplierId
            else -> false
        }
        if (!allowed) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
    }

    private fun authorizeSupplier(actor: ActorDto, request: CourierRequestHeaderEntity) {
        authorizationService.requireAnyRole(actor, AuthorizationService.SUPPLIER_ROLE)
        if (request.fulfillmentSourceType != EXTERNAL_SUPPLIER || request.supplierId == null) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        val supplierId = supplierRepository.findByTenantIdAndSupplierUserId(
            actor.tenantId,
            actor.userId,
        )?.id
        if (supplierId != request.supplierId) throw BusinessException(ErrorCode.ACCESS_DENIED)
    }

    private fun toDetailedDto(
        actor: ActorDto,
        request: CourierRequestHeaderEntity,
    ): CourierRequestDto {
        val details = courierRequestDetailRepository
            .findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
                request.tenantId,
                request.id,
            )
        return enrich(actor, listOf(request), mapOf(request.id to details)).single()
    }

    private fun enrich(
        actor: ActorDto,
        requests: List<CourierRequestHeaderEntity>,
        detailsByRequestId: Map<UUID, List<CourierRequestDetailEntity>>,
    ): List<CourierRequestDto> {
        if (requests.isEmpty()) return emptyList()
        val accountsById = accountRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            requests.map(CourierRequestHeaderEntity::accountId).distinct(),
        ).associateBy { it.id }
        val usersById = appUserRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            (requests.map(CourierRequestHeaderEntity::salesRepUserId) + requests.mapNotNull { it.shippingFeeConfirmedByUserId }).distinct(),
        ).associateBy { it.id }
        val supplierIds = requests.mapNotNull(CourierRequestHeaderEntity::supplierId).distinct()
        val suppliersById = if (supplierIds.isEmpty()) {
            emptyMap()
        } else {
            supplierRepository.findAllByTenantIdAndIdIn(actor.tenantId, supplierIds)
                .associateBy { it.id }
        }
        val details = detailsByRequestId.values.flatten()
        val variantsById = if (details.isEmpty()) {
            emptyMap()
        } else {
            productVariantRepository.findAllByTenantIdAndIdIn(
                actor.tenantId,
                details.map(CourierRequestDetailEntity::productVariantId).distinct(),
            ).associateBy { it.id }
        }
        val productsById = if (variantsById.isEmpty()) {
            emptyMap()
        } else {
            productRepository.findAllByTenantIdAndIdIn(
                actor.tenantId,
                variantsById.values.map { it.productId }.distinct(),
            ).associateBy { it.id }
        }
        val mappingsById = if (details.isEmpty()) {
            emptyMap()
        } else {
            val mappingIds = details.mapNotNull(CourierRequestDetailEntity::supplierProductMappingId)
                .distinct()
            supplierProductMappingRepository.findAllByTenantIdAndIdIn(
                actor.tenantId,
                mappingIds,
            ).associateBy { it.id }
        }
        val pricesByMappingId = if (mappingsById.isEmpty()) {
            emptyMap()
        } else {
            supplierProductPriceRepository
                .findAllByTenantIdAndSupplierProductMappingIdInOrderBySupplierProductMappingIdAscEffectiveFromDesc(
                    actor.tenantId,
                    mappingsById.keys,
                )
                .groupBy { it.supplierProductMappingId }
        }
        val adjustmentsByDetailId: Map<UUID, AuditEventEntity> = if (details.isEmpty()) {
            emptyMap()
        } else {
            auditEventRepository
                .findAllByTenantIdAndActionAndEntityTypeAndEntityIdInOrderByOccurredAtDesc(
                    actor.tenantId,
                    COURIER_PRICE_ADJUSTED,
                    "courier_request_detail",
                    details.map(CourierRequestDetailEntity::id),
                )
                .groupBy(AuditEventEntity::entityId)
                .mapValues { (_, events) -> events.first() }
        }
        val canViewPurchasePrices = actor.role in setOf(
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )

        return requests.map { request ->
            val requestedBusinessDate = request.requestedAt
                .atZone(BUSINESS_ZONE)
                .toLocalDate()
            val detailDtos = detailsByRequestId[request.id].orEmpty().map { detail ->
                val variant = variantsById[detail.productVariantId]
                val product = variant?.let { productsById[it.productId] }
                val mapping = detail.supplierProductMappingId?.let(mappingsById::get)
                val requestedPrice = detail.supplierProductMappingId
                    ?.let(pricesByMappingId::get)
                    .orEmpty()
                    .firstOrNull { price ->
                        !price.effectiveFrom.isAfter(requestedBusinessDate) &&
                            (price.effectiveTo == null || requestedBusinessDate.isBefore(price.effectiveTo))
                    }
                    ?.purchaseBaseUnitPrice
                val adjustment = adjustmentsByDetailId[detail.id]
                val adjustedPrice = adjustment
                    ?.metadata
                    ?.get("adjustedPurchaseBaseUnitPrice")
                    ?.toBigDecimalOrNull()
                val currentPrice = detail.purchaseUnitPriceSnapshot ?: adjustedPrice ?: requestedPrice
                courierEntityMapper.toDto(detail).copy(
                    priceProvenanceRefreshRequired = request.status in setOf(REQUESTED, IN_REVIEW, REVISION_REQUESTED) && CourierPriceProvenance.requiresRefresh(detail),
                    productCode = product?.code,
                    productName = product?.name,
                    variantName = variant?.displayName,
                    supplierProductCode = mapping?.supplierProductCode,
                    purchaseUnitPriceSnapshot = currentPrice.takeIf { canViewPurchasePrices },
                    requestedPurchaseUnitPrice = requestedPrice.takeIf { canViewPurchasePrices },
                    currentPurchaseUnitPrice = currentPrice.takeIf { canViewPurchasePrices },
                    purchasePriceAdjustmentReason = adjustment?.metadata?.get("reason")
                        ?.takeIf { canViewPurchasePrices },
                    purchasePriceAdjustedAt = adjustment?.occurredAt
                        ?.takeIf { canViewPurchasePrices },
                    requestLineMemo = detail.requestLineMemo,
                    supplierLineMemo = detail.supplierLineMemo,
                )
            }
            courierEntityMapper.toDto(request).copy(
                requestNo = request.courierRequestNo,
                accountName = accountsById[request.accountId]?.name,
                salesRepName = usersById[request.salesRepUserId]?.displayName,
                shippingFeeConfirmedByUserName = request.shippingFeeConfirmedByUserId?.let(usersById::get)?.displayName,
                supplierName = request.supplierId?.let(suppliersById::get)?.name,
                fulfillmentSourceType = request.fulfillmentSourceType,
                fulfillmentStockLocationId = request.fulfillmentStockLocationId,
                details = detailDtos,
                priceProvenanceRefreshRequired = detailDtos.any { it.priceProvenanceRefreshRequired },
            )
        }
    }

    private fun matches(
        existing: CourierRequestHeaderEntity,
        command: CreateCourierRequestCommandDto,
    ): Boolean {
        if (
            existing.accountId != command.accountId ||
            existing.fulfillmentSourceType != command.fulfillmentSourceType ||
            existing.supplierId != command.supplierId ||
            existing.fulfillmentStockLocationId != command.fulfillmentStockLocationId ||
            existing.salesRepUserId != command.actor.userId ||
            existing.note != normalize(command.note)
        ) {
            return false
        }
        val details = courierRequestDetailRepository
            .findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
                existing.tenantId,
                existing.id,
            )
        return details.size == command.lines.size &&
            details.zip(command.lines).all { (detail, line) ->
                detail.sourceOrderRequestId == line.sourceOrderRequestId &&
                    detail.productVariantId == line.productVariantId &&
                    detail.supplierProductMappingId == line.supplierProductMappingId &&
                    detail.requestedQuantity == line.requestedQuantity &&
                    detail.saleUnitPriceSnapshot.compareTo(line.saleUnitPrice) == 0 &&
                    detail.priceChangeReason == normalize(line.priceChangeReason)
            }
    }

    private fun validate(command: CreateCourierRequestCommandDto) {
        if (
            command.idempotencyKey.isBlank() ||
            command.fulfillmentSourceType !in FULFILLMENT_SOURCE_TYPES ||
            !validLines(command.lines)
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun validateLines(lines: List<com.pharmacy.backend.courier.dto.CourierRequestLineCommandDto>) {
        if (!validLines(lines)) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun validLines(
        lines: List<com.pharmacy.backend.courier.dto.CourierRequestLineCommandDto>,
    ): Boolean {
        val duplicateVariants = lines.groupingBy { it.productVariantId }
            .eachCount()
            .any { it.value > 1 }
        return lines.isNotEmpty() &&
            lines.size <= MAX_LINES &&
            !duplicateVariants &&
            lines.none {
                it.requestedQuantity <= 0 ||
                    it.saleUnitPrice.compareTo(BigDecimal.ZERO) < 0 ||
                    it.saleUnitPrice.stripTrailingZeros().scale() > 4 ||
                    (it.priceChangeReason?.length ?: 0) > MAX_PRICE_REASON_LENGTH
            }
    }

    private fun validateFulfillment(
        command: CreateCourierRequestCommandDto,
    ) {
        when (command.fulfillmentSourceType) {
            EXTERNAL_SUPPLIER -> {
                if (command.fulfillmentStockLocationId != null) {
                    throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                }
                val supplierId = command.supplierId
                    ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
                supplierRepository.findByTenantIdAndId(command.actor.tenantId, supplierId)
                    ?.takeIf { it.active && it.status == ACTIVE && it.courierDirectEnabled }
                    ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
            }
            TENANT_CENTRAL -> {
                if (command.supplierId != null) {
                    throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                }
                val locationId = command.fulfillmentStockLocationId
                    ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
                stockLocationRepository.findByTenantIdAndId(command.actor.tenantId, locationId)
                    ?.takeIf {
                        it.locationType == InventoryService.CENTRAL_LOCATION &&
                            it.status == InventoryService.ACTIVE_STATUS
                    }
                    ?: throw BusinessException(ErrorCode.STOCK_LOCATION_NOT_FOUND)
            }
            else -> throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
    }

    private fun validateFulfillmentLines(
        tenantId: UUID,
        sourceType: String,
        supplierId: UUID?,
        lines: List<com.pharmacy.backend.courier.dto.CourierRequestLineCommandDto>,
    ) {
        val variantsById = productVariantRepository.findAllByTenantIdAndIdIn(
            tenantId,
            lines.map { it.productVariantId },
        ).associateBy { it.id }
        val mappingIds = lines.mapNotNull { it.supplierProductMappingId }
        val mappingsById = if (mappingIds.isEmpty()) emptyMap() else {
            supplierProductMappingRepository.findAllByTenantIdAndIdIn(tenantId, mappingIds)
                .associateBy { it.id }
        }
        lines.forEach { line ->
            val variant = variantsById[line.productVariantId]
                ?: throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            if (variant.status != ACTIVE) {
                throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
            }
            if (sourceType == TENANT_CENTRAL) {
                if (line.supplierProductMappingId != null) {
                    throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                }
            } else {
                val requiredSupplierId = supplierId
                    ?: throw BusinessException(ErrorCode.SUPPLIER_NOT_FOUND)
                val mapping = mappingsById[line.supplierProductMappingId]
                    ?: throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
                if (
                    mapping.supplierId != requiredSupplierId ||
                    mapping.productId != variant.productId ||
                    !mapping.active ||
                    mapping.status != ACTIVE ||
                    !mapping.courierDirectEnabled
                ) {
                    throw BusinessException(ErrorCode.SUPPLIER_PRODUCT_NOT_FOUND)
                }
            }
        }
    }

    private fun markRevisionRequested(
        actor: ActorDto,
        request: CourierRequestHeaderEntity,
        reason: String,
    ): CourierRequestDto {
        if (request.status == REVISION_REQUESTED) return toDetailedDto(actor, request)
        if (request.status !in setOf(REQUESTED, IN_REVIEW) || reason.isBlank()) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        request.status = REVISION_REQUESTED
        request.note = listOfNotNull(request.note, "수정 요청 사유: ${reason.trim()}").joinToString("\n")
        request.updatedByUserId = actor.userId
        request.updatedAt = now
        courierRequestDetailRepository.findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(
            actor.tenantId,
            request.id,
        ).forEach { detail ->
            detail.status = PENDING
            detail.supplierLineMemo = reason.trim()
            detail.updatedAt = now
        }
        return toDetailedDto(actor, request)
    }

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "courier_request_header",
                entityId = entityId,
            ),
        )
    }

    private fun auditPriceOverride(actor: ActorDto, detail: CourierRequestDetailEntity, previousActual: BigDecimal?) {
        if (detail.priceOverriddenAt == null) return
        securityAuditService.record(SecurityAuditCommandDto(
            tenantId = actor.tenantId, actorUserId = actor.userId,
            action = "courier_request.price.overridden", entityType = "courier_request_detail", entityId = detail.id,
            metadata = mapOf(
                "courierRequestId" to detail.courierRequestId.toString(),
                "before_actual_price" to (previousActual ?: detail.recommendedSalePrice).toPlainString(),
                "after_actual_price" to detail.saleUnitPriceSnapshot.toPlainString(),
                "recommended_price" to detail.recommendedSalePrice.toPlainString(),
                "source_type" to detail.recommendedPriceSourceType,
                "source_id" to detail.recommendedPriceSourceId.toString(),
                "reference_date" to detail.recommendedPriceReferenceDate.toString(),
                "reason" to requireNotNull(detail.priceChangeReason),
                "overridden_at" to detail.priceOverriddenAt.toString(),
            ),
        ))
    }

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf(String::isNotBlank)

    private fun resolvePriceSnapshots(
        actor: ActorDto,
        accountId: UUID,
        lines: List<com.pharmacy.backend.courier.dto.CourierRequestLineCommandDto>,
    ): Map<UUID, CourierPriceSnapshot> {
        val variants = productVariantRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            lines.map { it.productVariantId }.toSet(),
        ).associateBy { it.id }
        if (variants.keys != lines.map { it.productVariantId }.toSet()) {
            throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        }
        val resolutions = recommendedSalePriceService.resolve(
            actor.tenantId,
            accountId,
            variants.values.map { it.productId }.toSet(),
        )
        return lines.associate { line ->
            val resolution = resolutions.getValue(variants.getValue(line.productVariantId).productId)
            val reason = normalize(line.priceChangeReason)
            if (line.saleUnitPrice.compareTo(resolution.recommendedPrice) != 0 && reason == null) {
                throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
            }
            line.productVariantId to CourierPriceSnapshot(
                recommendedPrice = resolution.recommendedPrice,
                sourceType = resolution.sourceType,
                sourceId = resolution.sourceId,
                referenceDate = resolution.referenceDate,
                priceChangeReason = reason,
            )
        }
    }

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun requestNumber(date: LocalDate, requestId: UUID): String =
        "CRQ-${date.format(DateTimeFormatter.BASIC_ISO_DATE)}-${requestId.toString().take(8).uppercase()}"

    private data class CourierPriceSnapshot(
        val recommendedPrice: BigDecimal,
        val sourceType: String,
        val sourceId: UUID,
        val referenceDate: LocalDate,
        val priceChangeReason: String?,
    )

    private companion object {
        val BUSINESS_ZONE: ZoneId = ZoneId.of("Asia/Seoul")
        const val ACTIVE = "active"
        const val EXTERNAL_SUPPLIER = "external_supplier"
        const val TENANT_CENTRAL = "tenant_central"
        const val REQUESTED = "requested"
        const val PENDING = "pending"
        const val IN_REVIEW = "in_review"
        const val REVISION_REQUESTED = "revision_requested"
        const val COURIER_PRICE_ADJUSTED = "courier_request.purchase_price_adjusted"
        const val CANCELLED = "cancelled"
        const val MAX_LINES = 100
        const val MAX_PRICE_REASON_LENGTH = 500
        val MIN_REQUESTED_AT: Instant = Instant.parse("1900-01-01T00:00:00Z")
        val MAX_REQUESTED_AT: Instant = Instant.parse("9999-12-31T23:59:59Z")
        val FULFILLMENT_SOURCE_TYPES = setOf(EXTERNAL_SUPPLIER, TENANT_CENTRAL)
    }
}
