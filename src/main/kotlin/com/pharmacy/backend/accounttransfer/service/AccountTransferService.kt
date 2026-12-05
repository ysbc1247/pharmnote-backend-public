package com.pharmacy.backend.accounttransfer.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.account.entity.AccountEntity
import com.pharmacy.backend.audit.repository.AuditEventRepository
import java.security.MessageDigest
import com.pharmacy.backend.accounttransfer.dto.AccountTransferDto
import com.pharmacy.backend.accounttransfer.dto.AccountTransferPreviewDto
import com.pharmacy.backend.accounttransfer.dto.CreateAccountTransferCommandDto
import com.pharmacy.backend.accounttransfer.entity.AccountTransferEntity
import com.pharmacy.backend.accounttransfer.mapper.AccountTransferEntityMapper
import com.pharmacy.backend.accounttransfer.repository.AccountTransferRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.auth.repository.AppUserRoleRepository
import com.pharmacy.backend.order.repository.OrderRequestRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.schedule.repository.VisitScheduleRepository
import com.pharmacy.backend.visit.repository.VisitSessionHeaderRepository
import java.time.Clock
import java.nio.charset.StandardCharsets
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccountTransferService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: AccountRepository,
    private val accountTransferRepository: AccountTransferRepository,
    private val appUserRepository: AppUserRepository,
    private val appUserRoleRepository: AppUserRoleRepository,
    private val visitScheduleRepository: VisitScheduleRepository,
    private val visitSessionHeaderRepository: VisitSessionHeaderRepository,
    private val orderRequestRepository: OrderRequestRepository,
    private val accountTransferEntityMapper: AccountTransferEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val auditEventRepository: AuditEventRepository,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun listTargets(actor: ActorDto, query: PageQueryDto): PageResultDto<com.pharmacy.backend.accounttransfer.dto.AccountTransferTargetDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val page = appUserRepository.searchFiltered(actor.tenantId, query.search?.trim().orEmpty(),
            AuthorizationService.SALES_REP_ROLE, ACTIVE,
            PageRequest.of(query.page, query.size, Sort.by("displayName", "id")))
        return PageResultDto(page.content.map { com.pharmacy.backend.accounttransfer.dto.AccountTransferTargetDto(it.id, it.displayName) },
            page.number, page.size, page.totalElements, page.totalPages)
    }

    @Transactional
    fun create(command: CreateAccountTransferCommandDto): AccountTransferDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        if (command.reason.isNullOrBlank() || command.reason.length > 500 ||
            command.idempotencyKey.isBlank() || command.idempotencyKey.length > 100) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val action = BusinessAuditAction.ACCOUNT_TRANSFERRED.code
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, action, command.idempotencyKey)
        val payloadHash = digest(listOf(
            command.actor.tenantId.toString(), command.actor.userId.toString(), command.accountId.toString(),
            command.toOwnerUserId.toString(), command.reason.trim(), command.versionToken.orEmpty(),
        ))
        val transferId = UUID.nameUUIDFromBytes(
            "account-transfer:${command.actor.tenantId}:${command.idempotencyKey}".toByteArray(StandardCharsets.UTF_8),
        )
        val existing = accountTransferRepository.findByTenantIdAndId(command.actor.tenantId, transferId)
        val receipt = auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId, action, command.idempotencyKey,
        )
        if (receipt != null) {
            // A stale owner cannot inspect another actor's receipt through a replay.
            if (AuthorizationService.ADMIN_ROLE !in command.actor.roles && receipt.actorUserId != command.actor.userId) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
            if (existing == null || receipt.entityId != existing.id ||
                receipt.actorUserId != command.actor.userId || receipt.payloadHash != payloadHash) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return accountTransferEntityMapper.toDto(existing)
        }
        if (existing != null) {
            authorizationService.requireOwnerOrAdmin(command.actor, existing.transferredByUserId)
            // Pre-receipt history can only replay its exact stored command, without an invented preview.
            if (existing.accountId != command.accountId || existing.toOwnerUserId != command.toOwnerUserId ||
                existing.transferredByUserId != command.actor.userId || existing.reason != command.reason.trim() ||
                command.versionToken != null) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return accountTransferEntityMapper.toDto(existing)
        }
        val account = accountRepository.findForUpdate(command.actor.tenantId, command.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(command.actor, account.ownerUserId)
        requireActiveSalesRepresentative(command.actor.tenantId, command.toOwnerUserId)
        val currentPreview = buildPreview(command.actor, account, command.toOwnerUserId)
        if (command.versionToken == null || command.versionToken != currentPreview.versionToken) {
            throw BusinessException(ErrorCode.CONFLICT)
        }
        if (!currentPreview.canTransfer) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val now = maxOf(clock.instant(), account.updatedAt.plusMillis(1))
        val transfer = AccountTransferEntity(
            id = transferId,
            tenantId = command.actor.tenantId,
            accountId = account.id,
            fromOwnerUserId = account.ownerUserId,
            toOwnerUserId = command.toOwnerUserId,
            receivableBalanceSnapshot = account.currentReceivableBalance,
            reason = command.reason.trim(),
            transferredAt = now,
            transferredByUserId = command.actor.userId,
            idempotencyKey = transferId.toString(),
            createdAt = now,
        )
        account.ownerUserId = command.toOwnerUserId
        account.updatedAt = now
        account.updatedByUserId = command.actor.userId
        visitScheduleRepository.transferScheduledVisit(
            command.actor.tenantId,
            account.id,
            command.toOwnerUserId,
            now,
        )
        orderRequestRepository.transferOpenResponsibility(
            command.actor.tenantId,
            account.id,
            command.toOwnerUserId,
            now,
        )
        jpaInsertRepository.insert(transfer)
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.ACCOUNT_TRANSFERRED.code,
                entityType = "account_transfer",
                entityId = transfer.id,
                idempotencyKey = command.idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = transfer.id,
                metadata = mapOf(
                    "accountId" to account.id.toString(),
                    "fromOwnerUserId" to transfer.fromOwnerUserId.toString(),
                    "toOwnerUserId" to transfer.toOwnerUserId.toString(),
                    "receivableBalanceSnapshot" to transfer.receivableBalanceSnapshot.toPlainString(),
                    "reason" to command.reason.trim(),
                ),
            ),
        )
        return accountTransferEntityMapper.toDto(transfer)
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<AccountTransferDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        val page = accountTransferRepository.findAllByTenantIdAndAccountId(
            actor.tenantId,
            accountId,
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "transferredAt", "id"),
            ),
        )
        return PageResultDto(
            items = page.content.map(accountTransferEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, transferId: UUID): AccountTransferDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val transfer = accountTransferRepository.findByTenantIdAndId(
            actor.tenantId,
            transferId,
        ) ?: throw BusinessException(ErrorCode.ACCOUNT_TRANSFER_NOT_FOUND)
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, transfer.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        return accountTransferEntityMapper.toDto(transfer)
    }

    @Transactional
    fun preview(
        actor: ActorDto,
        accountId: UUID,
        toOwnerUserId: UUID,
    ): AccountTransferPreviewDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val account = accountRepository.findForUpdate(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        requireActiveSalesRepresentative(actor.tenantId, toOwnerUserId)
        return buildPreview(actor, account, toOwnerUserId)
    }

    private fun buildPreview(actor: ActorDto, account: AccountEntity, toOwnerUserId: UUID): AccountTransferPreviewDto {
        val accountId = account.id
        val activeVisit = visitSessionHeaderRepository
            .existsByTenantIdAndAccountIdAndStatusIn(
                actor.tenantId,
                accountId,
                IN_PROGRESS_VISIT_STATUSES,
            )
        val sameOwner = account.ownerUserId == toOwnerUserId
        val blockers = buildList {
            if (sameOwner) add("same_owner")
            if (activeVisit) add("active_visit")
        }
        val scheduledCount = visitScheduleRepository.countByTenantIdAndAccountIdAndStatus(actor.tenantId, accountId, SCHEDULED)
        val openCount = orderRequestRepository.countByTenantIdAndAccountIdAndStatusIn(actor.tenantId, accountId, OPEN_ORDER_STATUSES)
        val version = digest(listOf(
            actor.tenantId.toString(), actor.userId.toString(), accountId.toString(),
            account.ownerUserId.toString(), toOwnerUserId.toString(), account.updatedAt.toString(),
            account.receivableVersion.toString(), account.currentReceivableBalance.stripTrailingZeros().toPlainString(),
            scheduledCount.toString(), openCount.toString(), activeVisit.toString(),
        ))
        return AccountTransferPreviewDto(
            accountId = account.id,
            fromOwnerUserId = account.ownerUserId,
            toOwnerUserId = toOwnerUserId,
            receivableBalance = account.currentReceivableBalance,
            scheduledVisitCount = scheduledCount,
            openOrderCount = openCount,
            activeVisit = activeVisit,
            canTransfer = blockers.isEmpty(),
            blockers = blockers,
            versionToken = version,
        )
    }

    private fun digest(fields: List<String>): String = MessageDigest.getInstance("SHA-256")
        .digest(fields.joinToString("") { "${it.length}:$it" }.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun requireActiveSalesRepresentative(tenantId: UUID, userId: UUID) {
        val user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            ?.takeIf { it.status == ACTIVE }
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        val hasSalesRole = user.role == AuthorizationService.SALES_REP_ROLE ||
            appUserRoleRepository.existsByIdTenantIdAndIdUserIdAndIdRoleCode(
                tenantId,
                userId,
                AuthorizationService.SALES_REP_ROLE,
            )
        if (!hasSalesRole) throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
    }

    private companion object {
        const val ACTIVE = "active"
        const val SCHEDULED = "scheduled"
        val IN_PROGRESS_VISIT_STATUSES = setOf("draft", "vehicle_check", "ready")
        val OPEN_ORDER_STATUSES = setOf("open", "partially_fulfilled")
    }
}
