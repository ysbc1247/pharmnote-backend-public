package com.pharmacy.backend.payment.service

import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.payment.dto.CreatePaymentCommandDto
import com.pharmacy.backend.payment.dto.PaymentDto
import com.pharmacy.backend.payment.dto.ReversePaymentCommandDto
import com.pharmacy.backend.payment.entity.PaymentEntity
import com.pharmacy.backend.payment.mapper.PaymentEntityMapper
import com.pharmacy.backend.payment.repository.PaymentRepository
import com.pharmacy.backend.receivable.dto.ReceivableEntryCommandDto
import com.pharmacy.backend.receivable.repository.ReceivableLedgerRepository
import com.pharmacy.backend.receivable.service.ReceivableService
import java.math.BigDecimal
import java.time.Clock
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PaymentService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: AccountRepository,
    private val paymentRepository: PaymentRepository,
    private val receivableLedgerRepository: ReceivableLedgerRepository,
    private val receivableService: ReceivableService,
    private val paymentEntityMapper: PaymentEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
) {

    @Transactional
    fun create(command: CreatePaymentCommandDto): PaymentDto {
        if (command.amount.stripTrailingZeros().scale() > 0 || command.amount.abs() >= BigDecimal("1000000000000000000")) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        if (
            command.amount.compareTo(BigDecimal.ZERO) <= 0 ||
            command.paymentMethod !in PAYMENT_METHODS ||
            command.idempotencyKey.isBlank()
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val account = getAuthorizedAccount(command.actor, command.accountId)
        paymentRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let { existing ->
            if (!matches(existing, command)) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toDto(existing)
        }
        val now = clock.instant()
        val paymentId = UUID.randomUUID()
        val payment = PaymentEntity(
            id = paymentId,
            tenantId = command.actor.tenantId,
            paymentGroupId = paymentId,
            primary = true,
            paymentKind = "collection",
            accountId = account.id,
            ownerUserId = account.ownerUserId,
            salesTransactionId = command.salesTransactionId,
            receivedByUserId = command.actor.userId,
            originalPaymentId = null,
            paymentMethod = command.paymentMethod,
            amount = command.amount,
            status = POSTED_STATUS,
            paidAt = command.paidAt,
            reference = command.reference?.trim()?.takeIf(String::isNotBlank),
            idempotencyKey = command.idempotencyKey,
            createdByUserId = command.actor.userId,
            createdAt = now,
        )
        jpaInsertRepository.insert(payment)
        val ledger = receivableService.applyEntry(
            ReceivableEntryCommandDto(
                tenantId = command.actor.tenantId,
                accountId = command.accountId,
                salesTransactionId = command.salesTransactionId,
                paymentId = payment.id,
                sourceType = "payment",
                sourceId = payment.id,
                entryType = ReceivableService.PAYMENT,
                signedAmount = command.amount.negate(),
                occurredAt = command.paidAt,
                idempotencyKey = "${command.idempotencyKey}:receivable",
                note = command.reference,
                createdByUserId = command.actor.userId,
            ),
        )
        audit(command.actor, BusinessAuditAction.PAYMENT_POSTED, payment.id)
        return paymentEntityMapper.toDto(payment, ledger.balanceAfter)
    }

    @Transactional
    fun reverse(command: ReversePaymentCommandDto): PaymentDto {
        if (command.reason.isBlank() || command.idempotencyKey.isBlank()) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        paymentRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        )?.let {
            if (it.originalPaymentId != command.paymentId) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return toDto(it)
        }
        val original = paymentRepository.findForUpdate(
            command.actor.tenantId,
            command.paymentId,
        ) ?: throw BusinessException(ErrorCode.PAYMENT_NOT_FOUND)
        getAuthorizedAccount(command.actor, original.accountId)
        if (original.status == REVERSED_STATUS || original.originalPaymentId != null) {
            throw BusinessException(ErrorCode.OPERATION_ALREADY_REVERSED)
        }
        val now = clock.instant()
        original.status = REVERSED_STATUS
        val reversal = PaymentEntity(
            id = UUID.randomUUID(),
            tenantId = command.actor.tenantId,
            paymentGroupId = original.paymentGroupId,
            primary = false,
            paymentKind = "reversal",
            accountId = original.accountId,
            ownerUserId = original.ownerUserId,
            salesTransactionId = original.salesTransactionId,
            receivedByUserId = command.actor.userId,
            originalPaymentId = original.id,
            paymentMethod = original.paymentMethod,
            amount = original.amount,
            status = POSTED_STATUS,
            paidAt = now,
            reference = command.reason.trim(),
            idempotencyKey = command.idempotencyKey,
            createdByUserId = command.actor.userId,
            createdAt = now,
        )
        jpaInsertRepository.insert(reversal)
        val ledger = receivableService.applyEntry(
            ReceivableEntryCommandDto(
                tenantId = command.actor.tenantId,
                accountId = original.accountId,
                salesTransactionId = original.salesTransactionId,
                paymentId = reversal.id,
                sourceType = "payment",
                sourceId = reversal.id,
                entryType = ReceivableService.REVERSAL,
                signedAmount = original.amount,
                occurredAt = now,
                idempotencyKey = "${command.idempotencyKey}:receivable",
                note = command.reason,
                createdByUserId = command.actor.userId,
            ),
        )
        audit(command.actor, BusinessAuditAction.PAYMENT_REVERSED, reversal.id)
        return paymentEntityMapper.toDto(reversal, ledger.balanceAfter)
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<PaymentDto> {
        getAuthorizedAccount(actor, accountId)
        val page = paymentRepository.findAllByTenantIdAndAccountId(
            actor.tenantId,
            accountId,
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "paidAt", "id"),
            ),
        )
        val ledgersByPaymentId = if (page.isEmpty) {
            emptyMap()
        } else {
            receivableLedgerRepository.findAllByTenantIdAndPaymentIdIn(
                actor.tenantId,
                page.content.map(PaymentEntity::id),
            ).groupBy { it.paymentId }
        }
        return PageResultDto(
            items = page.content.map { payment ->
                val ledger = ledgersByPaymentId[payment.id]
                    ?.singleOrNull()
                    ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
                paymentEntityMapper.toDto(payment, ledger.balanceAfter)
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    private fun getAuthorizedAccount(actor: ActorDto, accountId: UUID) =
        accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?.also {
                authorizationService.requireAnyRole(
                    actor,
                    AuthorizationService.ADMIN_ROLE,
                    AuthorizationService.SALES_REP_ROLE,
                )
                authorizationService.requireOwnerOrAdmin(actor, it.ownerUserId)
            }
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)

    private fun toDto(payment: PaymentEntity): PaymentDto {
        val balanceAfter = receivableLedgerRepository.findByTenantIdAndPaymentId(
            payment.tenantId,
            payment.id,
        )?.balanceAfter ?: throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        return paymentEntityMapper.toDto(payment, balanceAfter)
    }

    private fun matches(
        existing: PaymentEntity,
        command: CreatePaymentCommandDto,
    ): Boolean =
        existing.accountId == command.accountId &&
            existing.salesTransactionId == command.salesTransactionId &&
            existing.paymentMethod == command.paymentMethod &&
            existing.amount.compareTo(command.amount) == 0

    private fun audit(actor: ActorDto, action: BusinessAuditAction, entityId: UUID) {
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = actor.tenantId,
                actorUserId = actor.userId,
                action = action.code,
                entityType = "payment",
                entityId = entityId,
            ),
        )
    }

    private companion object {
        const val POSTED_STATUS = "posted"
        const val REVERSED_STATUS = "reversed"
        val PAYMENT_METHODS = setOf("cash", "bank_transfer", "card", "other")
    }
}
