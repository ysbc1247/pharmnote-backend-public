package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.auth.repository.AppUserRoleRepository
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.purchaserequest.dto.CreateSupplierOpeningBalanceCommandDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableAccountDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableLedgerDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableResponsibleUserDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentApplicationDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPaymentDto
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.mapper.PurchaseRequestEntityMapper
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPaymentApplicationRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPaymentRepository
import com.pharmacy.backend.purchase.repository.PurchaseTransactionHeaderRepository
import com.pharmacy.backend.supplier.repository.SupplierRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SupplierPayableService(
    private val accountRepository: SupplierPayableAccountRepository,
    private val ledgerRepository: SupplierPayableLedgerRepository,
    private val paymentRepository: SupplierPaymentRepository,
    private val applicationRepository: SupplierPaymentApplicationRepository,
    private val purchaseHeaderRepository: PurchaseTransactionHeaderRepository,
    private val supplierRepository: SupplierRepository,
    private val appUserRepository: AppUserRepository,
    private val appUserRoleRepository: AppUserRoleRepository,
    private val mapper: PurchaseRequestEntityMapper,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
    private val jpaInsertRepository: JpaInsertRepository,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        page: Int,
        size: Int,
        from: LocalDate? = null,
        to: LocalDate? = null,
    ): PageResultDto<SupplierPayableAccountDto> {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        if ((from == null) != (to == null) || (from != null && to != null && from.isAfter(to))) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val pageable = PageRequest.of(
            page,
            size,
            Sort.by(Sort.Direction.DESC, "updatedAt", "id"),
        )
        val accounts = when {
            AuthorizationService.ADMIN_ROLE in actor.roles ->
                accountRepository.findAllByTenantIdAndSettlementAccountType(
                    actor.tenantId,
                    EXTERNAL_SUPPLIER_PAYABLE,
                    pageable,
                )
            actor.role == AuthorizationService.SALES_REP_ROLE ->
                accountRepository.findAllByTenantIdAndResponsibleUserIdAndSettlementAccountType(
                    actor.tenantId,
                    actor.userId,
                    EXTERNAL_SUPPLIER_PAYABLE,
                    pageable,
                )
            else -> accountRepository.findAllByTenantIdAndSupplierId(
                actor.tenantId,
                supplierId(actor),
                pageable,
            )
        }
        val suppliersById = supplierRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            accounts.content.mapNotNull(SupplierPayableAccountEntity::supplierId).distinct(),
        ).associateBy { it.id }
        val usersById = appUserRepository.findAllByTenantIdAndIdIn(
            actor.tenantId,
            accounts.content.map(SupplierPayableAccountEntity::responsibleUserId).distinct(),
        ).associateBy { it.id }
        val accountIds = accounts.content.map(SupplierPayableAccountEntity::id)
        val ledgerAggregates = if (accountIds.isEmpty()) emptyMap() else {
            val values = if (from == null || to == null) {
                ledgerRepository.aggregateByAccountIds(actor.tenantId, accountIds)
            } else {
                ledgerRepository.aggregateByAccountIdsAndPeriod(actor.tenantId, accountIds, from, to)
            }
            values
                .associateBy { it.getSupplierPayableAccountId() }
        }
        val paymentAggregates = if (accountIds.isEmpty()) emptyMap() else {
            val values = if (from == null || to == null) {
                paymentRepository.aggregatePostedByAccountIds(actor.tenantId, accountIds)
            } else {
                paymentRepository.aggregatePostedByAccountIdsAndPeriod(actor.tenantId, accountIds, from, to)
            }
            values
                .associateBy { it.getSupplierPayableAccountId() }
        }
        return PageResultDto(
            items = accounts.content.map { account ->
                val ledger = ledgerAggregates[account.id]
                val payments = paymentAggregates[account.id]
                val current = account.currentPayableAmountCache
                mapper.toDto(account).copy(
                    supplierName = suppliersById[account.supplierId]?.name,
                    responsibleUserName = usersById[account.responsibleUserId]?.displayName,
                    openingBalanceAmount = ledger?.getOpeningBalanceAmount() ?: BigDecimal.ZERO,
                    totalGrossPurchaseAmount = ledger?.getTotalGrossPurchaseAmount() ?: BigDecimal.ZERO,
                    totalReturnAmount = ledger?.getTotalReturnAmount() ?: BigDecimal.ZERO,
                    totalPaymentAmount = payments?.getTotalPaymentAmount() ?: BigDecimal.ZERO,
                    currentReceivableAmount = current.max(BigDecimal.ZERO),
                    availableAdvanceAmount = current.negate().max(BigDecimal.ZERO),
                    latestTransactionAt = ledger?.getLatestTransactionAt(),
                    latestPaymentAt = payments?.getLatestPaymentAt(),
                )
            },
            page = accounts.number,
            size = accounts.size,
            totalElements = accounts.totalElements,
            totalPages = accounts.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun listResponsibleUsers(actor: ActorDto): List<SupplierPayableResponsibleUserDto> {
        authorizationService.requireAnyRole(actor, AuthorizationService.SUPPLIER_ROLE)
        val scopedSupplierId = supplierId(actor)
        val users = appUserRepository.findAllActiveByTenantIdAndRoleCode(
            actor.tenantId,
            AuthorizationService.SALES_REP_ROLE,
        )
        if (users.isEmpty()) return emptyList()
        val accountsByUser = users.map { it.id }
            .chunked(REFERENCE_BATCH_SIZE)
            .flatMap { userIds ->
                accountRepository.findAllByTenantIdAndSupplierIdAndResponsibleUserIdIn(
                    actor.tenantId,
                    scopedSupplierId,
                    userIds,
                )
            }
            .associateBy { it.responsibleUserId }
        val accountIds = accountsByUser.values.map { it.id }
        val openingsByAccount = if (accountIds.isEmpty()) {
            emptyMap()
        } else {
            accountIds.chunked(REFERENCE_BATCH_SIZE)
                .flatMap { ledgerRepository.findOpeningBalancesByAccountIds(actor.tenantId, it) }
                .associateBy { it.supplierPayableAccountId }
        }
        return users.map { user ->
            val account = accountsByUser[user.id]
            val opening = account?.let { openingsByAccount[it.id] }
            SupplierPayableResponsibleUserDto(
                id = user.id,
                name = user.displayName,
                openingBalanceRegistered = opening != null,
                openingBalanceAccountId = account?.id,
                openingBalanceAmount = opening?.amountDelta,
                openingBalanceEffectiveBusinessDate = opening?.effectiveBusinessDate,
                openingBalanceRemark = opening?.remark,
            )
        }
    }

    @Transactional
    fun createOpeningBalance(
        command: CreateSupplierOpeningBalanceCommandDto,
    ): SupplierPayableAccountDto {
        authorizationService.requireAnyRole(command.actor, AuthorizationService.SUPPLIER_ROLE)
        val remark = command.remark.trim()
        if (
            command.amount <= BigDecimal.ZERO ||
            remark.isBlank() ||
            command.effectiveBusinessDate > businessDate(command.actor.tenantId)
        ) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        val scopedSupplierId = supplierId(command.actor)
        val responsibleUser = appUserRepository.findByTenantIdAndId(
            command.actor.tenantId,
            command.responsibleUserId,
        )?.takeIf { it.status == ACTIVE }
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        if (!appUserRoleRepository.existsByIdTenantIdAndIdUserIdAndIdRoleCode(
                command.actor.tenantId,
                responsibleUser.id,
                AuthorizationService.SALES_REP_ROLE,
            )
        ) {
            throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        }

        findOpeningBalanceReplay(command, scopedSupplierId, remark)?.let { return it }

        supplierRepository.findForUpdateByTenantIdAndId(command.actor.tenantId, scopedSupplierId)
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        findOpeningBalanceReplay(command, scopedSupplierId, remark)?.let { return it }
        val existingAccount = accountRepository.findForUpdateBySupplierAndResponsibleUser(
            command.actor.tenantId,
            scopedSupplierId,
            command.responsibleUserId,
        )
        if (existingAccount != null && !existingAccount.active) {
            throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_INACTIVE)
        }
        existingAccount?.let { account ->
            if (ledgerRepository.findFirstByTenantIdAndSupplierPayableAccountIdAndEntryType(
                    command.actor.tenantId,
                    account.id,
                    OPENING_BALANCE,
                ) != null
            ) {
                throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_OPENING_BALANCE_EXISTS)
            }
        }

        val now = clock.instant()
        val account = existingAccount ?: SupplierPayableAccountEntity(
            id = deterministicId(
                "supplier-opening-account:${command.actor.tenantId}:$scopedSupplierId:${command.responsibleUserId}",
            ),
            tenantId = command.actor.tenantId,
            supplierId = scopedSupplierId,
            responsibleUserId = command.responsibleUserId,
            currentPayableAmountCache = BigDecimal.ZERO,
            payableVersion = 0,
            active = true,
            createdAt = now,
            updatedAt = now,
        ).also(jpaInsertRepository::insert)
        val nextSequence = (
            ledgerRepository.findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
                command.actor.tenantId,
                account.id,
            )?.ledgerSequenceNo ?: 0L
        ) + 1L
        val balanceAfter = account.currentPayableAmountCache.add(command.amount)
        account.currentPayableAmountCache = balanceAfter
        account.updatedAt = now
        val ledger = SupplierPayableLedgerEntity(
            id = deterministicId(
                "supplier-opening-ledger:${command.actor.tenantId}:${command.idempotencyKey}",
            ),
            tenantId = command.actor.tenantId,
            supplierPayableAccountId = account.id,
            ledgerSequenceNo = nextSequence,
            effectiveBusinessDate = command.effectiveBusinessDate,
            entryType = OPENING_BALANCE,
            amountDelta = command.amount,
            balanceAfter = balanceAfter,
            sourcePurchaseTransactionId = null,
            sourceSupplierPaymentId = null,
            reversalOfSupplierPayableLedgerId = null,
            idempotencyKey = command.idempotencyKey,
            createdByUserId = command.actor.userId,
            createdAt = now,
            remark = remark,
        )
        jpaInsertRepository.insertAndFlush(ledger)
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = "supplier_payable.opening_balance_created",
                entityType = "supplier_payable_ledger",
                entityId = ledger.id,
                idempotencyKey = command.idempotencyKey,
                metadata = mapOf(
                    "supplierPayableAccountId" to account.id.toString(),
                    "supplierId" to scopedSupplierId.toString(),
                    "responsibleUserId" to responsibleUser.id.toString(),
                    "effectiveBusinessDate" to command.effectiveBusinessDate.toString(),
                    "amount" to command.amount.toPlainString(),
                ),
            ),
        )
        return payableAccountDto(command.actor, account)
    }

    @Transactional(readOnly = true)
    fun ledger(
        actor: ActorDto,
        payableAccountId: UUID,
        page: Int,
        size: Int,
    ): PageResultDto<SupplierPayableLedgerDto> {
        val account = accountRepository.findByTenantIdAndIdAndSettlementAccountType(
            actor.tenantId,
            payableAccountId,
            EXTERNAL_SUPPLIER_PAYABLE,
        )
            ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        authorize(actor, account)
        val ledger = ledgerRepository.findAllByTenantIdAndSupplierPayableAccountId(
            actor.tenantId,
            payableAccountId,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "ledgerSequenceNo")),
        )
        val applicationsByTarget = if (ledger.isEmpty) {
            emptyMap()
        } else {
            applicationRepository.findAllByTenantIdAndTargetSupplierPayableLedgerIdIn(
                actor.tenantId,
                ledger.content.map { it.id },
            ).groupBy { it.targetSupplierPayableLedgerId }
        }
        val purchaseHeaders = ledger.content.mapNotNull { it.sourcePurchaseTransactionId }
            .distinct()
            .takeIf { it.isNotEmpty() }
            ?.let { purchaseHeaderRepository.findAllByTenantIdAndIdIn(actor.tenantId, it) }
            .orEmpty()
            .associateBy { it.id }
        return PageResultDto(
            items = ledger.content.map { entry ->
                val appliedAmount = applicationsByTarget[entry.id].orEmpty().fold(BigDecimal.ZERO) { total, row ->
                    if (row.applicationType == APPLICATION) total.add(row.appliedAmount)
                    else total.subtract(row.appliedAmount)
                }
                val target = entry.entryType in TARGET_ENTRY_TYPES && entry.amountDelta > BigDecimal.ZERO
                val remainingAmount = if (target) {
                    entry.amountDelta.subtract(appliedAmount).max(BigDecimal.ZERO)
                } else {
                    BigDecimal.ZERO
                }
                val purchase = entry.sourcePurchaseTransactionId?.let(purchaseHeaders::get)
                mapper.toDto(entry).copy(
                    remark = if (entry.remark == "external supplier courier purchase" && purchase?.courierShipmentId != null &&
                        entry.entryType == "purchase" && entry.idempotencyKey == "courier:${purchase.courierShipmentId}:payable")
                        "외부 매입처 택배 매입" else entry.remark,
                    sourcePurchaseTransactionNo = purchase?.purchaseTransactionNo,
                    sourcePurchaseChannel = purchase?.purchaseType,
                    grossPurchaseAmount = purchase?.grossPurchaseAmount ?: BigDecimal.ZERO,
                    returnAmount = purchase?.returnAmount ?: BigDecimal.ZERO,
                    appliedAmount = appliedAmount,
                    remainingAmount = remainingAmount,
                    settlementStatus = when {
                        !target -> NOT_APPLICABLE
                        remainingAmount == BigDecimal.ZERO -> SETTLED
                        appliedAmount > BigDecimal.ZERO -> PARTIALLY_SETTLED
                        else -> OPEN
                    },
                )
            },
            page = ledger.number,
            size = ledger.size,
            totalElements = ledger.totalElements,
            totalPages = ledger.totalPages,
        )
    }

    @Transactional(readOnly = true)
    fun payments(
        actor: ActorDto,
        payableAccountId: UUID,
        page: Int,
        size: Int,
    ): PageResultDto<SupplierPaymentDto> {
        val account = accountRepository.findByTenantIdAndIdAndSettlementAccountType(
            actor.tenantId,
            payableAccountId,
            EXTERNAL_SUPPLIER_PAYABLE,
        )
            ?: throw BusinessException(ErrorCode.SUPPLIER_PAYABLE_NOT_FOUND)
        authorize(actor, account)
        val payments = paymentRepository.findAllByTenantIdAndSupplierPayableAccountId(
            actor.tenantId,
            payableAccountId,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "postedAt", "id")),
        )
        val applicationsByPayment = if (payments.isEmpty) {
            emptyMap()
        } else {
            applicationRepository
                .findAllByTenantIdAndSupplierPaymentIdInOrderBySourceSelectionSequenceNoAscTargetSelectionSequenceNoAsc(
                    actor.tenantId,
                    payments.content.map { it.id },
                )
                .groupBy { it.supplierPaymentId }
        }
        val reversalsByOriginal = if (payments.isEmpty) emptyMap() else {
            paymentRepository.findAllByTenantIdAndReversalOfSupplierPaymentIdIn(
                actor.tenantId, payments.content.map { it.id },
            ).groupBy { it.reversalOfSupplierPaymentId }
                .mapValues { (_, rows) -> rows.singleOrNull() }
        }
        val paymentIds = payments.content.map { it.id } + reversalsByOriginal.values.mapNotNull { it?.id }
        val ledgersByPayment = if (paymentIds.isEmpty()) emptyMap() else {
            ledgerRepository.findAllByTenantIdAndSourceSupplierPaymentIdIn(actor.tenantId, paymentIds)
                .groupBy { it.sourceSupplierPaymentId }
                .mapValues { (_, rows) -> rows.singleOrNull() }
        }
        val usersById = if (payments.isEmpty) {
            emptyMap()
        } else {
            appUserRepository.findAllByTenantIdAndIdIn(
                actor.tenantId,
                (payments.content.map { it.recordedByUserId } +
                    reversalsByOriginal.values.mapNotNull { it?.recordedByUserId }).distinct(),
            ).associateBy { it.id }
        }
        return PageResultDto(
            items = payments.content.map { payment ->
                val ledger = ledgersByPayment[payment.id]
                val reversal = reversalsByOriginal[payment.id]
                val reversalLedger = reversal?.let { ledgersByPayment[it.id] }
                SupplierPaymentDto(
                    id = payment.id,
                    paymentNo = payment.paymentNo,
                    paymentDate = payment.paymentDate,
                    paymentAmount = payment.paymentAmount,
                    unappliedAmount = if (payment.status == "posted" && payment.reversalOfSupplierPaymentId == null) {
                        payment.unappliedAmountCache
                    } else BigDecimal.ZERO,
                    paymentMethodCode = payment.paymentMethodCode,
                    referenceText = payment.referenceText,
                    memo = payment.memo,
                    status = payment.status,
                    reversalOfSupplierPaymentId = payment.reversalOfSupplierPaymentId,
                    recordedByUserId = payment.recordedByUserId,
                    recordedByUserName = usersById[payment.recordedByUserId]?.displayName,
                    postedAt = payment.postedAt,
                    applications = applicationsByPayment[payment.id].orEmpty().map { application ->
                        SupplierPaymentApplicationDto(
                            id = application.id,
                            applicationBatchId = application.applicationBatchId,
                            supplierPaymentId = application.supplierPaymentId,
                            targetSupplierPayableLedgerId = application.targetSupplierPayableLedgerId,
                            sourceSelectionSequenceNo = application.sourceSelectionSequenceNo,
                            targetSelectionSequenceNo = application.targetSelectionSequenceNo,
                            appliedAmount = application.appliedAmount,
                            applicationType = application.applicationType,
                            reversalOfApplicationId = application.reversalOfApplicationId,
                            appliedAt = application.appliedAt,
                        )
                    },
                    balanceBefore = ledger?.let { it.balanceAfter.subtract(it.amountDelta) },
                    balanceAfter = ledger?.balanceAfter,
                    reversalSupplierPaymentId = reversal?.id,
                    reversedAt = reversal?.postedAt,
                    reversedByUserId = reversal?.recordedByUserId,
                    reversedByUserName = reversal?.recordedByUserId?.let { usersById[it]?.displayName },
                    reversalReason = reversal?.memo,
                    reversalBalanceAfter = reversalLedger?.balanceAfter,
                )
            },
            page = payments.number,
            size = payments.size,
            totalElements = payments.totalElements,
            totalPages = payments.totalPages,
        )
    }

    private fun authorize(actor: ActorDto, account: SupplierPayableAccountEntity) {
        authorizationService.requireAnyRole(
            actor,
            AuthorizationService.ADMIN_ROLE,
            AuthorizationService.SALES_REP_ROLE,
            AuthorizationService.SUPPLIER_ROLE,
        )
        if (AuthorizationService.ADMIN_ROLE in actor.roles) return
        if (actor.role == AuthorizationService.SALES_REP_ROLE) {
            if (account.responsibleUserId != actor.userId) {
                throw BusinessException(ErrorCode.ACCESS_DENIED)
            }
            return
        }
        if (account.supplierId != supplierId(actor)) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
    }

    private fun payableAccountDto(
        actor: ActorDto,
        account: SupplierPayableAccountEntity,
    ): SupplierPayableAccountDto {
        val ledger = ledgerRepository.aggregateByAccountIds(actor.tenantId, listOf(account.id)).firstOrNull()
        val payments = paymentRepository.aggregatePostedByAccountIds(
            actor.tenantId,
            listOf(account.id),
        ).firstOrNull()
        val current = account.currentPayableAmountCache
        return mapper.toDto(account).copy(
            supplierName = supplierRepository.findByTenantIdAndId(
                actor.tenantId,
                requireNotNull(account.supplierId),
            )?.name,
            responsibleUserName = appUserRepository.findByTenantIdAndId(
                actor.tenantId,
                account.responsibleUserId,
            )?.displayName,
            openingBalanceAmount = ledger?.getOpeningBalanceAmount() ?: BigDecimal.ZERO,
            totalGrossPurchaseAmount = ledger?.getTotalGrossPurchaseAmount() ?: BigDecimal.ZERO,
            totalReturnAmount = ledger?.getTotalReturnAmount() ?: BigDecimal.ZERO,
            totalPaymentAmount = payments?.getTotalPaymentAmount() ?: BigDecimal.ZERO,
            currentReceivableAmount = current.max(BigDecimal.ZERO),
            availableAdvanceAmount = current.negate().max(BigDecimal.ZERO),
            latestTransactionAt = ledger?.getLatestTransactionAt(),
            latestPaymentAt = payments?.getLatestPaymentAt(),
        )
    }

    private fun findOpeningBalanceReplay(
        command: CreateSupplierOpeningBalanceCommandDto,
        scopedSupplierId: UUID,
        remark: String,
    ): SupplierPayableAccountDto? {
        val existing = ledgerRepository.findByTenantIdAndIdempotencyKey(
            command.actor.tenantId,
            command.idempotencyKey,
        ) ?: return null
        val account = accountRepository.findByTenantIdAndIdAndSettlementAccountType(
            command.actor.tenantId,
            existing.supplierPayableAccountId,
            EXTERNAL_SUPPLIER_PAYABLE,
        ) ?: throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        if (
            existing.entryType != OPENING_BALANCE ||
            account.supplierId != scopedSupplierId ||
            account.responsibleUserId != command.responsibleUserId ||
            existing.effectiveBusinessDate != command.effectiveBusinessDate ||
            existing.amountDelta.compareTo(command.amount) != 0 ||
            existing.remark != remark
        ) {
            throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
        }
        return payableAccountDto(command.actor, account)
    }

    private fun supplierId(actor: ActorDto): UUID {
        val user = appUserRepository.findByTenantIdAndId(actor.tenantId, actor.userId)
            ?.takeIf { it.status == ACTIVE }
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        return user.supplierId
            ?: supplierRepository.findByTenantIdAndSupplierUserId(actor.tenantId, actor.userId)?.id
            ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
    }

    private fun businessDate(tenantId: UUID): LocalDate = LocalDate.now(
        clock.withZone(ZoneId.of(tenantService.getActiveTenant(tenantId).timezone)),
    )

    private fun deterministicId(value: String): UUID = UUID.nameUUIDFromBytes(
        value.toByteArray(StandardCharsets.UTF_8),
    )

    private companion object {
        const val EXTERNAL_SUPPLIER_PAYABLE = "external_supplier_payable"
        const val ACTIVE = "active"
        const val APPLICATION = "application"
        const val NOT_APPLICABLE = "not_applicable"
        const val SETTLED = "settled"
        const val PARTIALLY_SETTLED = "partially_settled"
        const val OPEN = "open"
        const val OPENING_BALANCE = "opening_balance"
        const val REFERENCE_BATCH_SIZE = 100
        val TARGET_ENTRY_TYPES = setOf("purchase", "opening_balance")
    }
}
