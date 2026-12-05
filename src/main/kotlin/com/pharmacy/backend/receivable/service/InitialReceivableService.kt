package com.pharmacy.backend.receivable.service

import com.pharmacy.backend.account.entity.AccountEntity
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.receivable.dto.InitialReceivableCommandDto
import com.pharmacy.backend.receivable.dto.InitialReceivableRegisteredDto
import com.pharmacy.backend.receivable.dto.InitialReceivableStatusDto
import com.pharmacy.backend.receivable.dto.ReceivableEntryCommandDto
import com.pharmacy.backend.receivable.entity.ReceivableLedgerEntity
import com.pharmacy.backend.receivable.repository.ReceivableLedgerRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class InitialReceivableService(
    private val accountRepository: AccountRepository,
    private val receivableLedgerRepository: ReceivableLedgerRepository,
    private val receivableService: ReceivableService,
    private val appUserRepository: AppUserRepository,
    private val tenantService: TenantService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun get(actor: ActorDto, accountId: UUID): InitialReceivableStatusDto {
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        requireScope(actor, account)
        return status(actor, account)
    }

    @Transactional
    fun create(command: InitialReceivableCommandDto): InitialReceivableRegisteredDto {
        val normalizedMemo = command.memo.trim()
        val normalizedIdempotencyKey = command.idempotencyKey.trim()

        val account = accountRepository.findForUpdate(command.actor.tenantId, command.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        requireScope(command.actor, account)
        validate(command, normalizedMemo, normalizedIdempotencyKey)
        receivableLedgerRepository.acquireIdempotencyLock(
            command.actor.tenantId,
            normalizedIdempotencyKey,
        )

        receivableLedgerRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            normalizedIdempotencyKey,
        )?.let { existing ->
            return replay(existing, account, command, normalizedMemo)
        }

        if (receivableLedgerRepository.findValidInitialReceivables(
                command.actor.tenantId,
                command.accountId,
            ).isNotEmpty()
        ) {
            throw BusinessException(ErrorCode.INITIAL_RECEIVABLE_ALREADY_REGISTERED)
        }
        if (receivableLedgerRepository.existsOperationalLedger(
                command.actor.tenantId,
                command.accountId,
            )
        ) {
            throw BusinessException(ErrorCode.INITIAL_RECEIVABLE_OPERATIONAL_LEDGER_EXISTS)
        }
        if (account.receivableVersion != command.expectedReceivableVersion) {
            throw BusinessException(ErrorCode.RECEIVABLE_VERSION_CONFLICT)
        }

        val now = clock.instant()
        val sourceId = deterministicId(
            "initial-receivable:${command.actor.tenantId}:$normalizedIdempotencyKey",
        )
        val entry = receivableService.applyEntry(
            ReceivableEntryCommandDto(
                tenantId = command.actor.tenantId,
                accountId = command.accountId,
                salesTransactionId = null,
                paymentId = null,
                entryType = ReceivableService.MIGRATION_BALANCE,
                signedAmount = command.amount,
                occurredAt = now,
                idempotencyKey = normalizedIdempotencyKey,
                note = normalizedMemo,
                createdByUserId = command.actor.userId,
                sourceType = MIGRATION,
                sourceId = sourceId,
                ledgerGroupId = sourceId,
                effectiveBusinessDate = command.effectiveBusinessDate,
            ),
        )
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.INITIAL_RECEIVABLE_REGISTERED.code,
                entityType = "receivable_ledger",
                entityId = entry.id,
                idempotencyKey = normalizedIdempotencyKey,
                metadata = mapOf(
                    "accountId" to command.accountId.toString(),
                    "effectiveBusinessDate" to command.effectiveBusinessDate.toString(),
                    "amount" to command.amount.toPlainString(),
                    "receivableVersionBefore" to command.expectedReceivableVersion.toString(),
                    "receivableVersionAfter" to account.receivableVersion.toString(),
                ),
            ),
        )
        return InitialReceivableRegisteredDto(
            rcvId = entry.id,
            accountId = entry.accountId,
            initialReceivableAmount = entry.signedAmount,
            currentReceivableAmount = entry.balanceAfter,
            receivableVersion = account.receivableVersion,
            effectiveBusinessDate = entry.effectiveBusinessDate,
            memo = entry.note ?: normalizedMemo,
            registeredAt = entry.createdAt,
            registeredByUserId = entry.createdByUserId,
            registeredByName = userName(command.actor.tenantId, entry.createdByUserId),
        )
    }

    private fun status(actor: ActorDto, account: AccountEntity): InitialReceivableStatusDto {
        val initial = receivableLedgerRepository.findValidInitialReceivables(
            actor.tenantId,
            account.id,
        ).firstOrNull()
        val operationalLedgerExists = receivableLedgerRepository.existsOperationalLedger(
            actor.tenantId,
            account.id,
        )
        val cannotCreateReason = when {
            initial != null -> ErrorCode.INITIAL_RECEIVABLE_ALREADY_REGISTERED.code
            operationalLedgerExists -> ErrorCode.INITIAL_RECEIVABLE_OPERATIONAL_LEDGER_EXISTS.code
            else -> null
        }
        return InitialReceivableStatusDto(
            accountId = account.id,
            initialReceivableRegistered = initial != null,
            initialReceivableAmount = initial?.signedAmount,
            currentReceivableAmount = account.currentReceivableBalance,
            receivableVersion = account.receivableVersion,
            effectiveBusinessDate = initial?.effectiveBusinessDate,
            memo = initial?.note,
            registeredAt = initial?.createdAt,
            registeredByUserId = initial?.createdByUserId,
            registeredByName = initial?.createdByUserId?.let { userName(actor.tenantId, it) },
            canCreate = cannotCreateReason == null,
            cannotCreateReason = cannotCreateReason,
        )
    }

    private fun replay(
        existing: ReceivableLedgerEntity,
        account: AccountEntity,
        command: InitialReceivableCommandDto,
        normalizedMemo: String,
    ): InitialReceivableRegisteredDto {
        if (
            existing.accountId != command.accountId ||
            existing.entryType != ReceivableService.MIGRATION_BALANCE ||
            existing.sourceType != MIGRATION ||
            existing.signedAmount.compareTo(command.amount) != 0 ||
            existing.effectiveBusinessDate != command.effectiveBusinessDate ||
            existing.note != normalizedMemo
        ) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_KEY_CONFLICT)
        }
        return InitialReceivableRegisteredDto(
            rcvId = existing.id,
            accountId = existing.accountId,
            initialReceivableAmount = existing.signedAmount,
            currentReceivableAmount = account.currentReceivableBalance,
            receivableVersion = account.receivableVersion,
            effectiveBusinessDate = existing.effectiveBusinessDate,
            memo = existing.note ?: normalizedMemo,
            registeredAt = existing.createdAt,
            registeredByUserId = existing.createdByUserId,
            registeredByName = userName(command.actor.tenantId, existing.createdByUserId),
        )
    }

    private fun validate(
        command: InitialReceivableCommandDto,
        normalizedMemo: String,
        normalizedIdempotencyKey: String,
    ) {
        if (
            command.amount <= BigDecimal.ZERO ||
            command.amount.stripTrailingZeros().scale() > 0 ||
            command.amount.precision() > MAX_AMOUNT_PRECISION
        ) {
            throw BusinessException(ErrorCode.INITIAL_RECEIVABLE_AMOUNT_INVALID)
        }
        if (command.effectiveBusinessDate > businessDate(command.actor.tenantId)) {
            throw BusinessException(ErrorCode.INITIAL_RECEIVABLE_DATE_NOT_ALLOWED)
        }
        if (
            normalizedMemo.isBlank() ||
            normalizedMemo.length > MAX_MEMO_LENGTH ||
            normalizedIdempotencyKey.isBlank() ||
            normalizedIdempotencyKey.length > MAX_IDEMPOTENCY_KEY_LENGTH ||
            command.expectedReceivableVersion < 0
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun requireScope(actor: ActorDto, account: AccountEntity) {
        if (AuthorizationService.ADMIN_ROLE in actor.roles) return
        if (AuthorizationService.SALES_REP_ROLE !in actor.roles) {
            throw BusinessException(ErrorCode.INITIAL_RECEIVABLE_PERMISSION_DENIED)
        }
        if (actor.userId != account.ownerUserId) {
            throw BusinessException(ErrorCode.ACCOUNT_SCOPE_FORBIDDEN)
        }
    }

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun userName(tenantId: UUID, userId: UUID): String? =
        appUserRepository.findByTenantIdAndId(tenantId, userId)?.displayName

    private fun deterministicId(value: String): UUID = UUID.nameUUIDFromBytes(
        value.toByteArray(StandardCharsets.UTF_8),
    )

    private companion object {
        const val MIGRATION = "migration"
        const val MAX_AMOUNT_PRECISION = 18
        const val MAX_MEMO_LENGTH = 1_000
        const val MAX_IDEMPOTENCY_KEY_LENGTH = 200
    }
}
