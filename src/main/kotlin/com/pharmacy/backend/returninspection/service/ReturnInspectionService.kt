package com.pharmacy.backend.returninspection.service

import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.InventoryMovementCommandDto
import com.pharmacy.backend.inventory.entity.InventoryMovementEntity
import com.pharmacy.backend.inventory.repository.InventoryMovementRepository
import com.pharmacy.backend.inventory.service.InventoryService
import com.pharmacy.backend.returninspection.dto.DisposeReturnCommandDto
import com.pharmacy.backend.returninspection.dto.ReturnInspectionDto
import com.pharmacy.backend.returninspection.entity.ReturnInspectionEntity
import com.pharmacy.backend.returninspection.mapper.ReturnInspectionEntityMapper
import com.pharmacy.backend.returninspection.repository.ReturnInspectionRepository
import java.time.Clock
import java.security.MessageDigest
import java.util.HexFormat
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ReturnInspectionService(
    private val returnInspectionRepository: ReturnInspectionRepository,
    private val inventoryMovementRepository: InventoryMovementRepository,
    private val auditEventRepository: AuditEventRepository,
    private val inventoryService: InventoryService,
    private val returnInspectionEntityMapper: ReturnInspectionEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<ReturnInspectionDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        val pageable = PageRequest.of(
            query.page,
            query.size,
        )
        val page = if (actor.role == AuthorizationService.ADMIN_ROLE) {
            returnInspectionRepository.findAllByTenantIdOrderByCreatedAtDescIdDesc(
                actor.tenantId,
                pageable,
            )
        } else {
            returnInspectionRepository.findAllOwnedBySalesRep(
                actor.tenantId,
                actor.userId,
                pageable,
            )
        }
        return PageResultDto(
            items = page.content.map(returnInspectionEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional
    fun dispose(command: DisposeReturnCommandDto): ReturnInspectionDto {
        authorizationService.requireAnyRole(
            command.actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        if (command.disposition !in DISPOSITIONS) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        auditEventRepository.acquireIdempotencyLock(
            command.actor.tenantId,
            BusinessAuditAction.RETURN_INSPECTION_COMPLETED.code,
            command.idempotencyKey,
        )
        val inspection = returnInspectionRepository.findForUpdate(
            command.actor.tenantId,
            command.inspectionId,
        ) ?: throw BusinessException(ErrorCode.RETURN_INSPECTION_NOT_FOUND)
        if (
            command.actor.role == AuthorizationService.SALES_REP_ROLE &&
            !returnInspectionRepository.isOwnedBySalesRep(
                command.actor.tenantId,
                inspection.id,
                command.actor.userId,
            )
        ) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        val payloadHash = payloadHash(command)
        auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId,
            BusinessAuditAction.RETURN_INSPECTION_COMPLETED.code,
            command.idempotencyKey,
        )?.let { receipt ->
            if (receipt.entityId != inspection.id || receipt.actorUserId != command.actor.userId ||
                receipt.payloadHash != payloadHash || inspection.status != COMPLETED
            ) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return returnInspectionEntityMapper.toDto(inspection)
        }
        if (replaysLegacyMovement(command, inspection)) {
            return returnInspectionEntityMapper.toDto(inspection)
        }
        val destinationStockLocationId = resolveDestination(command)
        if (
            (command.disposition == AVAILABLE && destinationStockLocationId == null) ||
            (command.disposition == DISPOSED && destinationStockLocationId != null)
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        if (inspection.status != INSPECTION_PENDING) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val pendingBalance = inventoryService.getBalanceForUpdate(
            command.actor.tenantId,
            inspection.stockLocationId,
            inspection.productVariantId,
        )
        val now = clock.instant()
        inventoryService.applyMovement(
            InventoryMovementCommandDto(
                tenantId = command.actor.tenantId,
                stockLocationId = inspection.stockLocationId,
                productVariantId = inspection.productVariantId,
                movementType = if (command.disposition == DISPOSED) {
                    InventoryService.RETURN_DISPOSED_OUT
                } else {
                    InventoryService.REVERSAL
                },
                signedQuantity = -inspection.quantity,
                unitCostSnapshot = pendingBalance.averageUnitCost,
                sourceType = "return_inspection",
                sourceId = inspection.id,
                sourceLineId = inspection.salesTransactionDetailId,
                occurredAt = now,
                idempotencyKey = "${command.idempotencyKey}:pending-out",
                createdByUserId = command.actor.userId,
                memo = command.reason,
            ),
        )
        if (command.disposition == AVAILABLE) {
            inventoryService.getLocationDto(
                command.actor.tenantId,
                destinationStockLocationId!!,
            )
            inventoryService.applyMovement(
                InventoryMovementCommandDto(
                    tenantId = command.actor.tenantId,
                    stockLocationId = destinationStockLocationId,
                    productVariantId = inspection.productVariantId,
                    movementType = InventoryService.RETURN_AVAILABLE_IN,
                    signedQuantity = inspection.quantity,
                    unitCostSnapshot = pendingBalance.averageUnitCost,
                    sourceType = "return_inspection",
                    sourceId = inspection.id,
                    sourceLineId = inspection.salesTransactionDetailId,
                    occurredAt = now,
                    idempotencyKey = "${command.idempotencyKey}:available-in",
                    createdByUserId = command.actor.userId,
                    memo = command.reason,
                ),
            )
        }
        if (command.disposition == AVAILABLE) {
            inspection.releasedQuantity = inspection.quantity
        } else {
            inspection.disposedQuantity = inspection.quantity
            inspection.lastDisposalReason = command.reason.trim()
        }
        inspection.remainingQuantity = 0
        inspection.status = COMPLETED
        inspection.inspectedByUserId = command.actor.userId
        inspection.inspectedAt = now
        inspection.lastProcessedAt = now
        inspection.lastProcessedByUserId = command.actor.userId
        inspection.reason = command.reason.trim()
        inspection.updatedAt = now
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.RETURN_INSPECTION_COMPLETED.code,
                entityType = "return_inventory_item",
                entityId = inspection.id,
                metadata = mapOf(
                    "disposition" to command.disposition,
                    "destination_stock_location_id" to (destinationStockLocationId?.toString() ?: ""),
                ),
                idempotencyKey = command.idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = inspection.id,
            ),
        )
        return returnInspectionEntityMapper.toDto(inspection)
    }

    private fun replaysLegacyMovement(
        command: DisposeReturnCommandDto,
        inspection: ReturnInspectionEntity,
    ): Boolean {
        val pendingOut = inventoryMovementRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId, "${command.idempotencyKey}:pending-out",
        )
        val availableIn = inventoryMovementRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId, "${command.idempotencyKey}:available-in",
        )
        if (pendingOut == null && availableIn == null) return false
        val available = command.disposition == AVAILABLE
        val pendingMovementType = if (available) InventoryService.REVERSAL else InventoryService.RETURN_DISPOSED_OUT
        val matchingDestination = if (available) {
            availableIn != null && matchesReceipt(availableIn, command, inspection) &&
                availableIn.movementType == InventoryService.RETURN_AVAILABLE_IN &&
                availableIn.signedQuantity == inspection.quantity &&
                (command.destinationStockLocationId == availableIn.stockLocationId ||
                    (command.destinationStockLocationId == null &&
                        command.actor.role == AuthorizationService.SALES_REP_ROLE))
        } else {
            availableIn == null && command.destinationStockLocationId == null
        }
        if (inspection.status != COMPLETED || inspection.inspectedByUserId != command.actor.userId ||
            inspection.reason != command.reason.trim() || pendingOut == null ||
            !matchesReceipt(pendingOut, command, inspection) ||
            pendingOut.stockLocationId != inspection.stockLocationId ||
            pendingOut.signedQuantity != -inspection.quantity ||
            pendingOut.movementType != pendingMovementType ||
            !matchingDestination || inspection.remainingQuantity != 0 ||
            (available && (inspection.releasedQuantity != inspection.quantity || inspection.disposedQuantity != 0)) ||
            (!available && (inspection.disposedQuantity != inspection.quantity || inspection.releasedQuantity != 0))
        ) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
        return true
    }

    private fun matchesReceipt(
        movement: InventoryMovementEntity,
        command: DisposeReturnCommandDto,
        inspection: ReturnInspectionEntity,
    ) = movement.sourceType == "return_inspection" && movement.sourceId == inspection.id &&
        movement.sourceLineId == inspection.salesTransactionDetailId &&
        movement.productVariantId == inspection.productVariantId &&
        movement.createdByUserId == command.actor.userId && movement.memo?.trim() == command.reason.trim()

    private fun payloadHash(command: DisposeReturnCommandDto): String {
        val values = listOf(
            command.actor.userId.toString(), command.inspectionId.toString(), command.disposition,
            command.destinationStockLocationId?.toString() ?: "", command.reason.trim(),
        )
        val payload = values.joinToString("") { "${it.length}:$it" }
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8)))
    }

    private fun resolveDestination(command: DisposeReturnCommandDto) =
        if (
            command.actor.role == AuthorizationService.SALES_REP_ROLE &&
            command.disposition == AVAILABLE
        ) {
            val vehicle = inventoryService.getVehicleLocation(command.actor)
            if (
                command.destinationStockLocationId != null &&
                command.destinationStockLocationId != vehicle.id
            ) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
            vehicle.id
        } else {
            command.destinationStockLocationId
        }

    private companion object {
        const val INSPECTION_PENDING = "pending_inspection"
        const val COMPLETED = "completed"
        const val AVAILABLE = "available"
        const val DISPOSED = "disposed"
        val DISPOSITIONS = setOf(AVAILABLE, DISPOSED)
    }
}
