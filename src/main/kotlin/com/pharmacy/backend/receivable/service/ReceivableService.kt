package com.pharmacy.backend.receivable.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.receivable.dto.ReceivableEntryCommandDto
import com.pharmacy.backend.receivable.dto.ReceivableLedgerDto
import com.pharmacy.backend.receivable.entity.ReceivableLedgerEntity
import com.pharmacy.backend.receivable.mapper.ReceivableEntityMapper
import com.pharmacy.backend.receivable.repository.ReceivableLedgerRepository
import java.math.BigDecimal
import java.time.Clock
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ReceivableService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: AccountRepository,
    private val receivableLedgerRepository: ReceivableLedgerRepository,
    private val receivableEntityMapper: ReceivableEntityMapper,
    private val authorizationService: AuthorizationService,
    private val clock: Clock,
    private val tenantService: com.pharmacy.backend.tenant.service.TenantService,
) {

    @Transactional
    fun applyEntry(command: ReceivableEntryCommandDto): ReceivableLedgerDto {
        if (
            command.signedAmount.compareTo(BigDecimal.ZERO) == 0 ||
            command.entryType !in ENTRY_TYPES ||
            command.idempotencyKey.isBlank()
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val account = accountRepository.findForUpdate(command.tenantId, command.accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        receivableLedgerRepository.findByTenantIdAndIdempotencyKey(
            command.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (!matches(existing, command)) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return receivableEntityMapper.toDto(existing)
        }
        val balanceAfter = account.currentReceivableBalance.add(command.signedAmount)
        val sourceId = command.sourceId
            ?: command.salesTransactionId
            ?: command.paymentId
            ?: UUID.randomUUID()
        val sourceType = command.sourceType ?: when {
            command.salesTransactionId != null -> "sales_transaction"
            command.paymentId != null -> "payment"
            else -> "manual"
        }
        val entry = ReceivableLedgerEntity(
            id = UUID.randomUUID(),
            tenantId = command.tenantId,
            accountId = command.accountId,
            currentOwnerUserId = account.ownerUserId,
            salesTransactionId = command.salesTransactionId,
            paymentId = command.paymentId,
            ledgerGroupId = command.ledgerGroupId ?: sourceId,
            ledgerSequenceNo = receivableLedgerRepository.findMaxLedgerSequenceNo(
                command.tenantId,
                command.accountId,
            ) + 1,
            groupSequenceNo = command.groupSequenceNo,
            sourceType = sourceType,
            sourceId = sourceId,
            entryType = command.entryType,
            signedAmount = command.signedAmount,
            balanceAfter = balanceAfter,
            balanceType = if (balanceAfter.signum() < 0) "advance" else "receivable",
            effectiveBusinessDate = command.effectiveBusinessDate
                ?: command.occurredAt.atZone(java.time.ZoneId.of(tenantService.getActiveTenant(command.tenantId).timezone)).toLocalDate(),
            occurredAt = command.occurredAt,
            idempotencyKey = command.idempotencyKey,
            note = command.note?.trim()?.takeIf(String::isNotBlank),
            createdByUserId = command.createdByUserId,
            createdAt = clock.instant(),
        )
        account.currentReceivableBalance = balanceAfter
        account.receivableVersion += 1
        account.updatedByUserId = command.createdByUserId
        account.updatedAt = clock.instant()
        jpaInsertRepository.insert(entry)
        return receivableEntityMapper.toDto(entry)
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<ReceivableLedgerDto> {
        val account = accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
        )
        authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        val page = receivableLedgerRepository.findAllByTenantIdAndAccountId(
            actor.tenantId,
            accountId,
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "occurredAt", "id"),
            ),
        )
        return PageResultDto(
            items = page.content.map(receivableEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun findSaleEntryBySalesTransaction(
        tenantId: UUID,
        salesTransactionId: UUID,
    ): ReceivableLedgerDto? =
        receivableLedgerRepository.findByTenantIdAndSalesTransactionIdAndEntryType(
            tenantId,
            salesTransactionId,
            SALE,
        )?.let(receivableEntityMapper::toDto)

    private fun matches(
        existing: ReceivableLedgerEntity,
        command: ReceivableEntryCommandDto,
    ): Boolean =
        existing.accountId == command.accountId &&
            existing.salesTransactionId == command.salesTransactionId &&
            existing.paymentId == command.paymentId &&
            existing.entryType == command.entryType &&
            existing.signedAmount.compareTo(command.signedAmount) == 0 &&
            (command.sourceType == null || existing.sourceType == command.sourceType) &&
            (command.sourceId == null || existing.sourceId == command.sourceId) &&
            (command.effectiveBusinessDate == null ||
                existing.effectiveBusinessDate == command.effectiveBusinessDate) &&
            existing.note == command.note?.trim()?.takeIf(String::isNotBlank)

    companion object {
        const val SALE = "sale"
        const val RETURN_CREDIT = "return_credit"
        const val PAYMENT = "payment"
        const val REVERSAL = "reversal"
        const val OPENING_BALANCE = "opening_balance"
        const val ADJUSTMENT = "adjustment"
        const val MIGRATION_BALANCE = "migration_balance"
        val ENTRY_TYPES = setOf(
            SALE,
            RETURN_CREDIT,
            PAYMENT,
            REVERSAL,
            OPENING_BALANCE,
            ADJUSTMENT,
            MIGRATION_BALANCE,
        )
    }
}
