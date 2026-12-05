package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.purchaserequest.dto.ReverseSupplierPaymentCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentReversalResultDto
import com.pharmacy.backend.purchaserequest.entity.SupplierPaymentApplicationEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPaymentEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPaymentApplicationRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPaymentRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.HexFormat
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Service
class SupplierPaymentReversalService(
    private val accountRepository: SupplierPayableAccountRepository,
    private val paymentRepository: SupplierPaymentRepository,
    private val ledgerRepository: SupplierPayableLedgerRepository,
    private val applicationRepository: SupplierPaymentApplicationRepository,
    private val userRepository: AppUserRepository,
    private val auditRepository: AuditEventRepository,
    private val authorizationService: AuthorizationService,
    private val auditService: SecurityAuditService,
    private val insertRepository: JpaInsertRepository,
    private val tenantService: TenantService,
    private val objectMapper: ObjectMapper,
    private val clock: Clock,
) {
    @Transactional
    fun reverse(command: ReverseSupplierPaymentCommandDto): SupplierPaymentReversalResultDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.ADMIN_ROLE)
        val user = userRepository.findByTenantIdAndId(command.actor.tenantId, command.actor.userId)
        if (user?.status != "active") throw BusinessException(ErrorCode.ACCESS_DENIED)
        val tenant = tenantService.getActiveTenant(command.actor.tenantId)
        val reason = command.reason.trim()
        if (reason.isEmpty() || reason.length > 500 || command.expectedPayableVersion < 0 ||
            command.idempotencyKey.isBlank() || command.idempotencyKey.length > 200
        ) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        auditRepository.acquireIdempotencyLock(command.actor.tenantId, ACTION, command.idempotencyKey)
        val account = accountRepository.findForUpdate(command.actor.tenantId, command.payableAccountId)
            ?.takeIf { it.settlementAccountType == "external_supplier_payable" }
            ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        val hash = hash(command, reason)
        auditRepository.findByTenantIdAndActionAndIdempotencyKey(command.actor.tenantId, ACTION, command.idempotencyKey)
            ?.let { receipt ->
                if (receipt.actorUserId != command.actor.userId || receipt.entityId != command.supplierPaymentId ||
                    receipt.payloadHash != hash || receipt.metadata["receipt.schemaVersion"] != "1"
                ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                return runCatching {
                    objectMapper.readValue(requireNotNull(receipt.metadata["receipt.result"]), SupplierPaymentReversalResultDto::class.java)
                }.getOrElse { throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT) }
            }
        if (paymentRepository.findByTenantIdAndIdempotencyKey(
                command.actor.tenantId, "${command.idempotencyKey}:reversal-payment",
            ) != null
        ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val original = paymentRepository.findAllForUpdate(command.actor.tenantId, listOf(command.supplierPaymentId))
            .singleOrNull()?.takeIf { it.supplierPayableAccountId == account.id }
            ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        if (original.status != "posted" || original.reversalOfSupplierPaymentId != null ||
            paymentRepository.findAllByTenantIdAndReversalOfSupplierPaymentIdIn(command.actor.tenantId, listOf(original.id)).isNotEmpty()
        ) throw BusinessException(ErrorCode.OPERATION_ALREADY_REVERSED)
        if (account.payableVersion != command.expectedPayableVersion) {
            throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_VERSION_CONFLICT)
        }
        val originalLedger = ledgerRepository.findByTenantIdAndSourceSupplierPaymentId(command.actor.tenantId, original.id)
            ?.takeIf { it.supplierPayableAccountId == account.id && it.entryType == "payment" &&
                it.amountDelta.compareTo(original.paymentAmount.negate()) == 0 }
            ?: throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val applications = applicationRepository
            .findAllByTenantIdAndSupplierPaymentIdInOrderBySourceSelectionSequenceNoAscTargetSelectionSequenceNoAsc(
                command.actor.tenantId, listOf(original.id),
            )
        if (applications.any { it.supplierPayableAccountId != account.id }) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
        val originals = applications.filter { it.applicationType == "application" }.associateBy { it.id }
        val reversed = applications.filter { it.applicationType == "reversal" }.groupBy { it.reversalOfApplicationId }
        if (reversed.keys.any { it !in originals }) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val remaining = originals.values.map { row ->
            val amount = row.appliedAmount.subtract(reversed[row.id].orEmpty().fold(BigDecimal.ZERO) { sum, inverse ->
                if (inverse.targetSupplierPayableLedgerId != row.targetSupplierPayableLedgerId) {
                    throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
                }
                sum.add(inverse.appliedAmount)
            })
            if (amount < BigDecimal.ZERO) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            row to amount
        }.filter { it.second > BigDecimal.ZERO }
        val applied = remaining.fold(BigDecimal.ZERO) { sum, pair -> sum.add(pair.second) }
        if (original.paymentAmount <= BigDecimal.ZERO || applied > original.paymentAmount ||
            original.unappliedAmountCache.compareTo(original.paymentAmount.subtract(applied)) != 0
        ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)

        val before = account.currentPayableAmountCache
        val after = before.add(original.paymentAmount)
        if (after.abs() >= MAX_AMOUNT_EXCLUSIVE) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val now = clock.instant()
        val date = LocalDate.now(clock.withZone(ZoneId.of(tenant.timezone)))
        val reversalId = UUID.nameUUIDFromBytes("supplier-payment-reversal:${command.actor.tenantId}:${command.idempotencyKey}".toByteArray())
        val ledgerId = UUID.randomUUID()
        val batchId = UUID.randomUUID()
        insertRepository.insert(SupplierPaymentEntity(
            id = reversalId, tenantId = original.tenantId, supplierPayableAccountId = account.id,
            supplierId = original.supplierId, responsibleUserId = original.responsibleUserId,
            paymentNo = "SPR-${reversalId.toString().replace("-", "").take(12).uppercase()}",
            paymentDate = date, paymentAmount = original.paymentAmount,
            paymentMethodCode = original.paymentMethodCode, referenceText = original.referenceText,
            status = "posted", reversalOfSupplierPaymentId = original.id,
            idempotencyKey = "${command.idempotencyKey}:reversal-payment", recordedByUserId = command.actor.userId,
            postedAt = now, memo = reason, unappliedAmountCache = BigDecimal.ZERO,
        ))
        insertRepository.insert(SupplierPayableLedgerEntity(
            id = ledgerId, tenantId = original.tenantId, supplierPayableAccountId = account.id,
            ledgerSequenceNo = (ledgerRepository.findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
                original.tenantId, account.id,
            )?.ledgerSequenceNo ?: 0) + 1,
            effectiveBusinessDate = date, entryType = "payment_reversal", amountDelta = original.paymentAmount,
            balanceAfter = after, sourcePurchaseTransactionId = null, sourceSupplierPaymentId = reversalId,
            reversalOfSupplierPayableLedgerId = originalLedger.id,
            idempotencyKey = "${command.idempotencyKey}:reversal-ledger", createdByUserId = command.actor.userId,
            createdAt = now, remark = reason,
        ))
        insertRepository.insertAll(remaining.mapIndexed { index, (row, amount) ->
            SupplierPaymentApplicationEntity(
                id = UUID.randomUUID(), tenantId = original.tenantId, supplierPayableAccountId = account.id,
                applicationBatchId = batchId, supplierPaymentId = original.id,
                targetSupplierPayableLedgerId = row.targetSupplierPayableLedgerId,
                sourceSelectionSequenceNo = row.sourceSelectionSequenceNo,
                targetSelectionSequenceNo = row.targetSelectionSequenceNo,
                appliedAmount = amount, applicationType = "reversal", reversalOfApplicationId = row.id,
                idempotencyKey = "${command.idempotencyKey}:application:$index", appliedByUserId = command.actor.userId,
                appliedAt = now,
            )
        })
        original.status = "reversed"
        original.unappliedAmountCache = original.paymentAmount
        original.applicationVersion += remaining.size
        account.currentPayableAmountCache = after
        account.updatedAt = now
        val result = SupplierPaymentReversalResultDto(
            original.id, reversalId, ledgerId, original.paymentAmount, date, now, command.actor.userId, reason,
            before, after, after.max(BigDecimal.ZERO), after.negate().max(BigDecimal.ZERO),
        )
        auditService.record(SecurityAuditCommandDto(
            tenantId = original.tenantId, actorUserId = command.actor.userId, action = ACTION,
            entityType = "supplier_payment", entityId = original.id, idempotencyKey = command.idempotencyKey,
            payloadHash = hash, resultReferenceId = reversalId,
            metadata = mapOf("payableAccountId" to account.id.toString(), "reason" to reason,
                "receipt.schemaVersion" to "1", "receipt.result" to objectMapper.writeValueAsString(result)),
        ))
        return result
    }

    private fun hash(command: ReverseSupplierPaymentCommandDto, reason: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(objectMapper.writeValueAsBytes(linkedMapOf(
            "actor" to command.actor.userId.toString(), "account" to command.payableAccountId.toString(),
            "payment" to command.supplierPaymentId.toString(), "version" to command.expectedPayableVersion,
            "reason" to reason,
        ))))

    private companion object {
        const val ACTION = "supplier_payment.reversed"
        val MAX_AMOUNT_EXCLUSIVE = BigDecimal("1000000000000000000")
    }
}
