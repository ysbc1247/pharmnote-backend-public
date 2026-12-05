package com.pharmacy.backend.sales.service

import tools.jackson.databind.ObjectMapper
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.receivable.dto.ReceivableEntryCommandDto
import com.pharmacy.backend.receivable.service.ReceivableService
import com.pharmacy.backend.returninspection.entity.ReturnInspectionEntity
import com.pharmacy.backend.sales.dto.*
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.entity.SalesTransactionHeaderEntity
import com.pharmacy.backend.sales.repository.SalesTransactionDetailRepository
import com.pharmacy.backend.sales.repository.SalesTransactionHeaderRepository
import com.pharmacy.backend.tenant.service.TenantService
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

@Service
class ManualSalesTransactionService(
    private val headers: SalesTransactionHeaderRepository,
    private val details: SalesTransactionDetailRepository,
    private val insert: JpaInsertRepository,
    private val accounts: AccountRepository,
    private val users: AppUserRepository,
    private val userRoles: com.pharmacy.backend.auth.repository.AppUserRoleRepository,
    private val authorization: AuthorizationService,
    private val tenantService: TenantService,
    private val pricing: ManualSalesPricingService,
    private val inventory: InventoryService,
    private val receivables: ReceivableService,
    private val audits: AuditEventRepository,
    private val auditService: SecurityAuditService,
    private val json: ObjectMapper,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(actor: ActorDto, status: String?, accountId: UUID?, page: PageQueryDto): PageResultDto<ManualSalesTransactionDto> {
        admin(actor)
        if (status != null && status !in setOf("draft", "posted", "reversed")) invalid()
        val found = headers.findManualPage(actor.tenantId, status.orEmpty(), accountId,
            PageRequest.of(page.page, page.size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))))
        val rows = if (found.isEmpty) emptyMap() else details
            .findAllByTenantIdAndSalesTransactionIdInOrderBySalesTransactionIdAscCreatedAtAsc(actor.tenantId, found.content.map { it.id })
            .groupBy { it.salesTransactionId }
        return PageResultDto(found.content.map { view(it, rows[it.id].orEmpty()) }, found.number, found.size, found.totalElements, found.totalPages)
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, id: UUID): ManualSalesTransactionDto {
        admin(actor)
        return detailed(find(actor, id, false))
    }

    @Transactional(readOnly = true)
    fun preview(actor: ActorDto, request: ManualSalesDraftRequest): ManualSalesTransactionDto {
        admin(actor)
        val location = validateContext(actor, request)
        val header = newHeader(actor, request, location, UUID.randomUUID())
        val rows = pricing.build(actor, request, header.id, location, false)
        totals(header, rows)
        return view(header, rows).copy(id = null, salesTransactionNo = null, status = "preview", createdAt = null)
    }

    @Transactional
    fun create(actor: ActorDto, request: ManualSalesDraftRequest): ManualSalesTransactionDto {
        admin(actor)
        return mutate(actor, "sales.manual.draft_created", request.idempotencyKey, request) {
            val location = validateContext(actor, request)
            if (headers.findByTenantIdAndIdempotencyKey(actor.tenantId, request.idempotencyKey!!) != null)
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            val header = newHeader(actor, request, location, UUID.randomUUID())
            val rows = pricing.build(actor, request, header.id, location, false)
            totals(header, rows)
            insert.insert(header)
            insert.insertAllAndFlush(rows)
            view(header, rows)
        }
    }

    @Transactional
    fun update(actor: ActorDto, id: UUID, request: ManualSalesDraftRequest): ManualSalesTransactionDto {
        admin(actor)
        return mutate(actor, "sales.manual.draft_updated", request.idempotencyKey, listOf(id, request)) {
            val header = find(actor, id, true)
            draftVersion(header, request.expectedVersion)
            val location = validateContext(actor, request)
            val rows = pricing.build(actor, request, id, location, false)
            details.deleteAllInBatch(details.findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(actor.tenantId, id))
            header.accountId = request.accountId
            header.salesRepUserId = request.ownerUserId
            // STH is a DATE column, represented as UTC midnight for the legacy entity adapter.
            header.transactionAt = request.businessDate.atStartOfDay(ZoneOffset.UTC).toInstant()
            header.manualEntryReason = request.manualEntryReason.trim()
            header.note = request.memo?.trim()?.takeIf(String::isNotBlank)
            header.inventorySourceStockLocationId = location
            header.updatedAt = clock.instant()
            totals(header, rows)
            insert.insertAllAndFlush(rows)
            view(header, rows)
        }
    }

    @Transactional
    fun post(actor: ActorDto, id: UUID, request: PostManualSalesRequest): ManualSalesTransactionDto {
        admin(actor)
        return mutate(actor, "sales.manual.posted", request.idempotencyKey, listOf(id, request)) {
            val header = find(actor, id, true)
            draftVersion(header, request.expectedVersion)
            val stored = details.findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(actor.tenantId, id)
            val input = restore(header, stored)
            val location = validateContext(actor, input)
            val current = pricing.build(actor, input, id, location, true)
            if (location != header.inventorySourceStockLocationId || fingerprint(stored) != fingerprint(current))
                throw BusinessException(ErrorCode.CONFLICT)
            val now = clock.instant()
            header.status = "posted"
            header.postedByUserId = actor.userId
            header.postedAt = now
            header.updatedAt = now
            val occurredAt = input.businessDate.atStartOfDay(zone(actor)).toInstant()
            val inspection = if (stored.any { it.lineType == "return" })
                inventory.getLocationByType(actor.tenantId, InventoryService.INSPECTION_LOCATION).id else null
            stored.sortedBy { it.productVariantId }.forEach { line ->
                val returning = line.lineType == "return"
                val movement = inventory.applyMovement(InventoryMovementCommandDto(
                    tenantId = actor.tenantId, stockLocationId = if (returning) inspection!! else location,
                    productVariantId = line.productVariantId,
                    movementType = when (line.lineType) {
                        "return" -> InventoryService.RETURN_PENDING_IN
                        "sample" -> InventoryService.SAMPLE_OUT
                        else -> InventoryService.SALE_OUT
                    },
                    signedQuantity = if (returning) line.quantity else -line.quantity,
                    unitCostSnapshot = line.unitCostSnapshot, internalSupplyUnitCostSnapshot = line.internalSupplyCostUnitSnapshot,
                    sourceType = "sales_transaction", sourceId = id, sourceLineId = line.id,
                    effectiveBusinessDate = input.businessDate, occurredAt = occurredAt, idempotencyKey = "manual:$id:inventory:${line.id}", createdByUserId = actor.userId))
                line.inventoryOutMovementId = movement.id
                if (returning) insert.insert(ReturnInspectionEntity(
                    id = UUID.randomUUID(), tenantId = actor.tenantId, salesTransactionDetailId = line.id,
                    stockLocationId = inspection!!, productVariantId = line.productVariantId, quantity = line.quantity,
                    status = "pending_inspection", inspectedByUserId = null, inspectedAt = null, reason = line.returnReasonCode,
                    createdAt = now, updatedAt = now, entityVersion = 0, ownerUserId = header.salesRepUserId,
                    accountId = header.accountId, returnUnitPrice = line.unitPriceSnapshot,
                    companyCostUnitSnapshot = line.unitCostSnapshot, internalSupplyCostUnitSnapshot = line.internalSupplyCostUnitSnapshot))
                if (line.priceOverrideReason != null || (returning && line.originalSalesTransactionDetailId == null)) {
                    auditService.record(SecurityAuditCommandDto(
                        tenantId = actor.tenantId, actorUserId = actor.userId,
                        action = if (returning && line.originalSalesTransactionDetailId == null) "sales.unlinked_return.posted" else "sales.price_overridden",
                        entityType = "sales_transaction_detail", entityId = line.id,
                        metadata = mapOf("recommended_price" to line.recommendedSaleUnitPriceSnapshot.toPlainString(),
                            "actual_price" to line.unitPriceSnapshot.toPlainString(), "price_source_type" to line.priceSourceType,
                            "reason" to (line.priceOverrideReason ?: line.unlinkedReturnReason.orEmpty()))))
                }
            }
            listOf("sale" to header.subtotalAmount, "return_credit" to header.discountAmount.negate())
                .forEachIndexed { index, (type, amount) ->
                    if (amount.signum() != 0) receivables.applyEntry(ReceivableEntryCommandDto(
                        tenantId = actor.tenantId, accountId = header.accountId, salesTransactionId = id, paymentId = null,
                        entryType = type, signedAmount = amount, occurredAt = occurredAt,
                        idempotencyKey = "manual:$id:receivable:$type", note = header.note, createdByUserId = actor.userId,
                        ledgerGroupId = id, effectiveBusinessDate = input.businessDate, groupSequenceNo = index + 1))
                }
            headers.flush()
            view(header, stored)
        }
    }

    private fun validateContext(actor: ActorDto, request: ManualSalesDraftRequest): UUID {
        if (request.manualEntryReason.isBlank() || request.manualEntryReason.length > 1000 ||
            request.businessDate > LocalDate.now(clock.withZone(zone(actor)))) invalid()
        val account = accounts.findByTenantIdAndId(actor.tenantId, request.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        if (account.status != "active") invalid()
        val owner = users.findByTenantIdAndId(actor.tenantId, request.ownerUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        if (owner.status != "active" || !userRoles.existsByIdTenantIdAndIdUserIdAndIdRoleCode(actor.tenantId, owner.id, "sales_rep")) throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        return inventory.getVehicleLocation(ActorDto(actor.tenantId, owner.id, AuthorizationService.SALES_REP_ROLE)).id
    }

    private fun newHeader(actor: ActorDto, request: ManualSalesDraftRequest, location: UUID, id: UUID): SalesTransactionHeaderEntity {
        val now = clock.instant()
        return SalesTransactionHeaderEntity(id = id, tenantId = actor.tenantId, accountId = request.accountId,
            salesRepUserId = request.ownerUserId, visitSessionId = null, courierShipmentId = null, originalTransactionId = null,
            transactionType = "sale", status = "draft", transactionAt = request.businessDate.atStartOfDay(ZoneOffset.UTC).toInstant(),
            subtotalAmount = BigDecimal.ZERO, discountAmount = BigDecimal.ZERO, totalAmount = BigDecimal.ZERO,
            signatureStorageKey = null, signatureSha256 = null, postedAt = null, idempotencyKey = request.idempotencyKey,
            note = request.memo?.trim()?.takeIf(String::isNotBlank), createdAt = now, updatedAt = now, entityVersion = 0,
            salesChannel = "manual", inventorySourceStockLocationId = location, createdByUserId = actor.userId,
            manualEntryReason = request.manualEntryReason.trim(), postedByUserId = null)
    }

    private fun restore(h: SalesTransactionHeaderEntity, rows: List<SalesTransactionDetailEntity>) = ManualSalesDraftRequest(
        accountId = h.accountId, ownerUserId = h.salesRepUserId, businessDate = h.transactionAt.atZone(ZoneOffset.UTC).toLocalDate(),
        manualEntryReason = h.manualEntryReason.orEmpty(), memo = h.note,
        lines = rows.map { d -> ManualSalesLineInput(d.productVariantId, d.lineType, d.quantity, d.unitPriceSnapshot,
            d.priceOverrideReason, d.originalSalesTransactionDetailId, d.returnReasonCode, d.unlinkedReturnReason, d.memo) })

    private fun totals(h: SalesTransactionHeaderEntity, rows: List<SalesTransactionDetailEntity>) {
        h.subtotalAmount = rows.filter { it.lineType == "sale" }.fold(BigDecimal.ZERO) { sum, row -> sum + row.amount }
        h.discountAmount = rows.filter { it.lineType == "return" }.fold(BigDecimal.ZERO) { sum, row -> sum - row.amount }
        h.totalAmount = h.subtotalAmount - h.discountAmount
        val actions = rows.map { it.lineType }.toSet()
        h.transactionType = if (actions.size == 1) actions.single() else "sale_return"
        if (listOf(h.subtotalAmount, h.discountAmount, h.totalAmount).any { it.abs() >= BigDecimal("1000000000000000000") }) invalid()
    }

    private fun view(h: SalesTransactionHeaderEntity, rows: List<SalesTransactionDetailEntity>) = ManualSalesTransactionDto(
        h.id, h.salesTransactionNo, h.status, h.entityVersion, h.accountId, h.salesRepUserId,
        h.transactionAt.atZone(ZoneOffset.UTC).toLocalDate(), h.manualEntryReason.orEmpty(), h.note, h.transactionType,
        h.createdByUserId, h.postedByUserId, h.createdAt, h.postedAt, h.subtotalAmount, h.discountAmount, h.totalAmount,
        h.inventorySourceStockLocationId,
        rows.sortedWith(compareBy<SalesTransactionDetailEntity> { it.productVariantId }.thenBy { it.lineType }.thenBy { it.originalSalesTransactionDetailId }).map(::lineView))

    private fun lineView(d: SalesTransactionDetailEntity) = ManualSalesLineDto(d.id, d.productVariantId, d.lineType, d.quantity,
        d.unitPriceSnapshot, d.priceOverrideReason, d.originalSalesTransactionDetailId, d.returnReasonCode, d.unlinkedReturnReason, d.memo,
        d.recommendedSaleUnitPriceSnapshot, d.priceSourceType, d.priceSourceId, d.priceReferenceDate,
        d.unitCostSnapshot, d.internalSupplyCostUnitSnapshot, d.amount, d.costAmount, d.internalSupplyAmount,
        d.companyMarginAmount, d.repMarginAmount, d.totalMarginAmount)

    private fun fingerprint(rows: List<SalesTransactionDetailEntity>): String = rows
        .sortedWith(compareBy<SalesTransactionDetailEntity> { it.productVariantId }.thenBy { it.lineType }.thenBy { it.originalSalesTransactionDetailId })
        .joinToString("|") { d -> listOf(d.productVariantId, d.lineType, d.quantity, d.unitPriceSnapshot,
            d.amount, d.unitCostSnapshot, d.dispatchUnitPriceSnapshot, d.costAmount, d.purchaseUnitPriceSnapshot,
            d.defaultSalePriceSnapshot, d.recommendedRetailPriceSnapshot, d.recommendedSaleUnitPriceSnapshot,
            d.priceSourceType, d.priceSourceId, d.priceReferenceDate, d.internalSupplyCostUnitSnapshot,
            d.internalSupplyAmount, d.companyMarginAmount, d.repMarginAmount, d.totalMarginAmount,
            d.originalSalesTransactionDetailId).joinToString(":") { if (it is BigDecimal) it.stripTrailingZeros().toPlainString() else it.toString() } }

    private fun detailed(h: SalesTransactionHeaderEntity) = view(h, details.findAllByTenantIdAndSalesTransactionIdOrderByCreatedAt(h.tenantId, h.id))
    private fun find(actor: ActorDto, id: UUID, lock: Boolean): SalesTransactionHeaderEntity {
        val header = (if (lock) headers.findForUpdate(actor.tenantId, id) else headers.findByTenantIdAndId(actor.tenantId, id))
            ?: throw BusinessException(ErrorCode.SALES_TRANSACTION_NOT_FOUND)
        if (header.salesChannel != "manual" || header.originalTransactionId != null) throw BusinessException(ErrorCode.SALES_TRANSACTION_NOT_FOUND)
        return header
    }
    private fun draftVersion(header: SalesTransactionHeaderEntity, version: Long?) {
        if (header.status != "draft" || version == null || header.entityVersion != version) throw BusinessException(ErrorCode.CONFLICT)
    }
    private fun zone(actor: ActorDto) = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
    private fun admin(actor: ActorDto) = authorization.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
    private fun invalid(): Nothing = throw BusinessException(ErrorCode.VALIDATION_FAILED)

    private fun mutate(actor: ActorDto, action: String, key: String?, payload: Any, work: () -> ManualSalesTransactionDto): ManualSalesTransactionDto {
        if (key.isNullOrBlank() || key.length > 100) invalid()
        val hash = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(listOf(actor.userId, payload)))
            .joinToString("") { "%02x".format(it) }
        audits.acquireIdempotencyLock(actor.tenantId, "sales.transaction", key)
        audits.findByTenantIdAndActionAndIdempotencyKey(actor.tenantId, action, key)?.let { receipt ->
            if (receipt.payloadHash != hash) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            return json.readValue(receipt.metadata.getValue("response"), ManualSalesTransactionDto::class.java)
        }
        if (audits.findAllByTenantIdAndIdempotencyKey(actor.tenantId, key).any { it.action.startsWith("sales.manual.") })
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val result = work()
        auditService.record(SecurityAuditCommandDto(tenantId = actor.tenantId, actorUserId = actor.userId,
            action = action, entityType = "sales_transaction_header", entityId = result.id!!,
            idempotencyKey = key, payloadHash = hash, resultReferenceId = result.id,
            metadata = mapOf("response" to json.writeValueAsString(result))))
        return result
    }
}
