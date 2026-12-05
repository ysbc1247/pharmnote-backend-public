package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.entity.AuditEventEntity
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.purchaserequest.dto.ApplySupplierPaymentCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentApplicationResultDto
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPaymentApplicationEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPaymentEntity
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPaymentApplicationRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPaymentRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.security.MessageDigest
import java.util.HexFormat
import tools.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SupplierPaymentApplicationService(
    private val jpaInsertRepository: JpaInsertRepository,
    private val accountRepository: SupplierPayableAccountRepository,
    private val ledgerRepository: SupplierPayableLedgerRepository,
    private val paymentRepository: SupplierPaymentRepository,
    private val applicationRepository: SupplierPaymentApplicationRepository,
    private val appUserRepository: AppUserRepository,
    private val supplierRepository: SupplierRepository,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val auditEventRepository: AuditEventRepository,
    private val objectMapper: ObjectMapper,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional
    fun apply(command: ApplySupplierPaymentCommandDto): SupplierPaymentApplicationResultDto {
        validate(command)
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SUPPLIER_ROLE)
        val today = businessDate(command)
        if (command.paymentDate?.isAfter(today) == true) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        auditEventRepository.acquireIdempotencyLock(command.actor.tenantId, PAYMENT_ACTION, command.idempotencyKey)
        val batchId = deterministicId(
            "supplier-payment-application:${command.actor.tenantId}:${command.idempotencyKey}",
        )
        val account = accountRepository.findForUpdate(
            command.actor.tenantId,
            command.payableAccountId,
        ) ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        if (account.settlementAccountType != EXTERNAL_SUPPLIER_PAYABLE) {
            throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        }
        val supplierId = requireNotNull(account.supplierId)
        authorize(command, supplierId)
        if (!account.active) throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_INACTIVE)
        val payloadHash = payloadHash(command)
        auditEventRepository.findByTenantIdAndActionAndIdempotencyKey(
            command.actor.tenantId, PAYMENT_ACTION, command.idempotencyKey,
        )?.let { receipt ->
            return replay(command, receipt, batchId, payloadHash)
        }
        if (paymentRepository.findByTenantIdAndIdempotencyKey(command.actor.tenantId, "${command.idempotencyKey}:cash") != null ||
            applicationRepository.findByTenantIdAndIdempotencyKey(command.actor.tenantId, "${command.idempotencyKey}:application:0") != null
        ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        if (account.payableVersion != command.expectedPayableVersion) {
            throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_VERSION_CONFLICT)
        }

        val targets = if (command.targetLedgerIdsInSelectionOrder.isEmpty()) {
            ledgerRepository.findAllPaymentTargetsForUpdate(command.actor.tenantId, account.id)
        } else {
            val targetsById = ledgerRepository.findAllForUpdate(
                command.actor.tenantId,
                command.targetLedgerIdsInSelectionOrder,
            ).associateBy { it.id }
            if (targetsById.size != command.targetLedgerIdsInSelectionOrder.toSet().size) {
                throw BusinessException(ErrorCode.VALIDATION_FAILED)
            }
            command.targetLedgerIdsInSelectionOrder.map { targetsById.getValue(it) }
        }
        if (targets.any {
                it.supplierPayableAccountId != account.id ||
                    it.amountDelta <= BigDecimal.ZERO ||
                    it.entryType !in TARGET_ENTRY_TYPES
            }
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }

        val advancesById = if (command.advancePaymentIdsInSelectionOrder.isEmpty()) {
            emptyMap()
        } else {
            paymentRepository.findAllForUpdate(
                command.actor.tenantId,
                command.advancePaymentIdsInSelectionOrder,
            ).associateBy { it.id }
        }
        if (advancesById.size != command.advancePaymentIdsInSelectionOrder.toSet().size) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val advances = command.advancePaymentIdsInSelectionOrder.map { advancesById.getValue(it) }
        if (advances.any {
                it.supplierPayableAccountId != account.id ||
                    it.status != POSTED ||
                    it.reversalOfSupplierPaymentId != null ||
                    it.unappliedAmountCache <= BigDecimal.ZERO
            }
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }

        val now = clock.instant()
        val cash = command.cashAmount.takeIf { it > BigDecimal.ZERO }?.let { amount ->
            val payment = SupplierPaymentEntity(
                id = deterministicId("supplier-payment:${command.actor.tenantId}:${command.idempotencyKey}"),
                tenantId = command.actor.tenantId,
                supplierPayableAccountId = account.id,
                supplierId = supplierId,
                responsibleUserId = account.responsibleUserId,
                paymentNo = "SPY-${batchId.toString().replace("-", "").take(12).uppercase()}",
                paymentDate = command.paymentDate ?: today,
                paymentAmount = amount,
                paymentMethodCode = command.paymentMethodCode,
                referenceText = normalize(command.referenceText),
                status = POSTED,
                reversalOfSupplierPaymentId = null,
                idempotencyKey = "${command.idempotencyKey}:cash",
                recordedByUserId = command.actor.userId,
                postedAt = now,
                memo = normalize(command.memo),
            )
            jpaInsertRepository.insert(payment)
            val current = account.currentPayableAmountCache.subtract(amount)
            if (current.abs() >= MAX_AMOUNT_EXCLUSIVE) throw BusinessException(ErrorCode.VALIDATION_FAILED)
            jpaInsertRepository.insert(
                SupplierPayableLedgerEntity(
                    id = UUID.randomUUID(),
                    tenantId = command.actor.tenantId,
                    supplierPayableAccountId = account.id,
                    ledgerSequenceNo = nextLedgerSequence(command.actor.tenantId, account.id),
                    effectiveBusinessDate = payment.paymentDate,
                    entryType = "payment",
                    amountDelta = amount.negate(),
                    balanceAfter = current,
                    sourcePurchaseTransactionId = null,
                    sourceSupplierPaymentId = payment.id,
                    reversalOfSupplierPayableLedgerId = null,
                    idempotencyKey = "${command.idempotencyKey}:cash-ledger",
                    createdByUserId = command.actor.userId,
                    createdAt = now,
                    remark = normalize(command.memo),
                ),
            )
            account.currentPayableAmountCache = current
            account.updatedAt = now
            payment
        }

        val sources = advances + listOfNotNull(cash)
        val appliedByTarget = targets.map { it.id }.chunked(100).flatMap { ids ->
            applicationRepository.sumAppliedToTargets(command.actor.tenantId, ids)
        }.associate { it.getTargetId() to it.getAppliedAmount() }
        val remainingByTarget = targets.associate { target ->
            val applied = appliedByTarget[target.id] ?: BigDecimal.ZERO
            target.id to target.amountDelta.subtract(applied).max(BigDecimal.ZERO)
        }.toMutableMap()
        val applications = mutableListOf<SupplierPaymentApplicationEntity>()
        var applicationSequence = 0
        sources.forEachIndexed { sourceIndex, source ->
            val initialApplicationCount = applications.size
            var available = source.unappliedAmountCache
            for ((targetIndex, target) in targets.withIndex()) {
                if (available <= BigDecimal.ZERO) break
                val outstanding = remainingByTarget.getValue(target.id)
                if (outstanding <= BigDecimal.ZERO) continue
                val applied = available.min(outstanding)
                applications += SupplierPaymentApplicationEntity(
                    id = UUID.randomUUID(),
                    tenantId = command.actor.tenantId,
                    supplierPayableAccountId = account.id,
                    applicationBatchId = batchId,
                    supplierPaymentId = source.id,
                    targetSupplierPayableLedgerId = target.id,
                    sourceSelectionSequenceNo = sourceIndex + 1,
                    targetSelectionSequenceNo = targetIndex + 1,
                    appliedAmount = applied,
                    applicationType = "application",
                    reversalOfApplicationId = null,
                    idempotencyKey = "${command.idempotencyKey}:application:${applicationSequence++}",
                    appliedByUserId = command.actor.userId,
                    appliedAt = now,
                )
                available = available.subtract(applied)
                remainingByTarget[target.id] = outstanding.subtract(applied)
            }
            source.unappliedAmountCache = available
            source.applicationVersion += applications.size - initialApplicationCount
        }
        if (applications.isEmpty() && cash == null) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        jpaInsertRepository.insertAll(applications)
        val response = result(batchId, cash, applications, account.currentPayableAmountCache)
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = PAYMENT_ACTION,
                entityType = "supplier_payment_application",
                entityId = batchId,
                idempotencyKey = command.idempotencyKey,
                payloadHash = payloadHash,
                resultReferenceId = cash?.id ?: batchId,
                metadata = mapOf(
                    "payableAccountId" to account.id.toString(),
                    "sourceCount" to sources.size.toString(),
                    "targetCount" to targets.size.toString(),
                    "receipt.schemaVersion" to "1",
                    "receipt.result" to objectMapper.writeValueAsString(response),
                ),
            ),
        )
        return response
    }

    private fun authorize(command: ApplySupplierPaymentCommandDto, supplierId: UUID) {
        val user = appUserRepository.findByTenantIdAndId(command.actor.tenantId, command.actor.userId)
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        if (user.status != "active") throw BusinessException(ErrorCode.ACCESS_DENIED)
        val scopedSupplierId = user.supplierId
            ?: supplierRepository.findByTenantIdAndSupplierUserId(
                command.actor.tenantId,
                command.actor.userId,
            )?.id
        if (scopedSupplierId != supplierId) throw BusinessException(ErrorCode.ACCESS_DENIED)
        val supplier = supplierRepository.findByTenantIdAndId(command.actor.tenantId, supplierId)
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        if (!supplier.active) throw BusinessException(ErrorCode.ACCESS_DENIED)
    }

    private fun validate(command: ApplySupplierPaymentCommandDto) {
        if (
            command.cashAmount < BigDecimal.ZERO ||
            command.cashAmount.stripTrailingZeros().scale() > 0 ||
            command.cashAmount >= MAX_AMOUNT_EXCLUSIVE ||
            command.expectedPayableVersion < 0 ||
            command.idempotencyKey.isBlank() || command.idempotencyKey.length > 200 ||
            (command.referenceText?.length ?: 0) > 200 || (command.memo?.length ?: 0) > 500 ||
            command.targetLedgerIdsInSelectionOrder.size > 100 || command.advancePaymentIdsInSelectionOrder.size > 100 ||
            command.paymentMethodCode !in PAYMENT_METHODS ||
            command.targetLedgerIdsInSelectionOrder.size != command.targetLedgerIdsInSelectionOrder.toSet().size ||
            command.advancePaymentIdsInSelectionOrder.size != command.advancePaymentIdsInSelectionOrder.toSet().size ||
            (command.cashAmount.signum() == 0 && command.advancePaymentIdsInSelectionOrder.isEmpty())
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
    }

    private fun replay(
        command: ApplySupplierPaymentCommandDto,
        receipt: AuditEventEntity,
        batchId: UUID,
        payloadHash: String,
    ): SupplierPaymentApplicationResultDto {
        if (receipt.actorUserId != command.actor.userId || receipt.entityId != batchId ||
            receipt.metadata["payableAccountId"] != command.payableAccountId.toString()
        ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        if (receipt.payloadHash != null) {
            if (receipt.payloadHash != payloadHash || receipt.metadata["receipt.schemaVersion"] != "1") {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return runCatching {
                objectMapper.readValue(requireNotNull(receipt.metadata["receipt.result"]), SupplierPaymentApplicationResultDto::class.java)
            }.getOrElse { throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT) }
        }

        // Old aggregate cash commands have enough immutable SPY/SPL evidence to replay.
        // Legacy advance-only selections did not save a balance snapshot and cannot be reconstructed safely.
        if (command.cashAmount.signum() <= 0 || command.advancePaymentIdsInSelectionOrder.isNotEmpty() ||
            command.targetLedgerIdsInSelectionOrder.isNotEmpty() || receipt.metadata["sourceCount"] != "1"
        ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val cash = paymentRepository.findByTenantIdAndIdempotencyKey(command.actor.tenantId, "${command.idempotencyKey}:cash")
            ?: throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        if (cash.supplierPayableAccountId != command.payableAccountId || cash.recordedByUserId != command.actor.userId ||
            cash.paymentAmount.compareTo(command.cashAmount) != 0 || cash.paymentMethodCode != command.paymentMethodCode ||
            cash.referenceText != normalize(command.referenceText) || cash.memo != normalize(command.memo) ||
            (command.paymentDate != null && command.paymentDate != cash.paymentDate)
        ) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val ledger = ledgerRepository.findByTenantIdAndSourceSupplierPaymentId(command.actor.tenantId, cash.id)
            ?: throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        val applications = applicationRepository
            .findAllByTenantIdAndApplicationBatchIdOrderBySourceSelectionSequenceNoAscTargetSelectionSequenceNoAsc(
                command.actor.tenantId, batchId,
            )
        if (applications.any { it.supplierPaymentId != cash.id || it.appliedByUserId != command.actor.userId }) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
        val applied = applications.fold(BigDecimal.ZERO) { total, row -> total.add(row.appliedAmount) }
        return result(batchId, cash, applications, ledger.balanceAfter).copy(
            unappliedCashAmount = cash.paymentAmount.subtract(applied),
        )
    }

    private fun payloadHash(command: ApplySupplierPaymentCommandDto): String {
        val payload = linkedMapOf(
            "actorId" to command.actor.userId.toString(),
            "accountId" to command.payableAccountId.toString(),
            "expectedVersion" to command.expectedPayableVersion.toString(),
            "paymentDate" to command.paymentDate?.toString(),
            "cashAmount" to command.cashAmount.stripTrailingZeros().toPlainString(),
            "method" to command.paymentMethodCode,
            "reference" to normalize(command.referenceText),
            "memo" to normalize(command.memo),
            "advances" to command.advancePaymentIdsInSelectionOrder.map(UUID::toString),
            "targets" to command.targetLedgerIdsInSelectionOrder.map(UUID::toString),
        )
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
            objectMapper.writeValueAsBytes(payload),
        ))
    }

    private fun nextLedgerSequence(tenantId: UUID, accountId: UUID): Long =
        (ledgerRepository.findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
            tenantId,
            accountId,
        )?.ledgerSequenceNo ?: 0L) + 1L

    private fun businessDate(command: ApplySupplierPaymentCommandDto): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(command.actor.tenantId).timezone)),
    )

    private fun result(
        batchId: UUID,
        cash: SupplierPaymentEntity?,
        applications: List<SupplierPaymentApplicationEntity>,
        balanceAfter: BigDecimal,
    ) = SupplierPaymentApplicationResultDto(
        applicationBatchId = batchId,
        cashSupplierPaymentId = cash?.id,
        cashSupplierPaymentNo = cash?.paymentNo,
        appliedAmount = applications.fold(BigDecimal.ZERO) { total, row -> total.add(row.appliedAmount) },
        unappliedCashAmount = cash?.unappliedAmountCache ?: BigDecimal.ZERO,
        currentReceivableAmount = balanceAfter.max(BigDecimal.ZERO),
        availableAdvanceAmount = balanceAfter.negate().max(BigDecimal.ZERO),
        applicationIds = applications.map { it.id },
    )

    private fun deterministicId(value: String): UUID = UUID.nameUUIDFromBytes(
        value.toByteArray(StandardCharsets.UTF_8),
    )

    private fun normalize(value: String?): String? = value?.trim()?.takeIf(String::isNotBlank)

    private companion object {
        const val EXTERNAL_SUPPLIER_PAYABLE = "external_supplier_payable"
        const val POSTED = "posted"
        const val PAYMENT_ACTION = "supplier_payment.applied"
        val MAX_AMOUNT_EXCLUSIVE = BigDecimal("1000000000000000000")
        val PAYMENT_METHODS = setOf("cash", "bank_transfer", "card", "other")
        val TARGET_ENTRY_TYPES = setOf("purchase", "opening_balance")
    }
}
