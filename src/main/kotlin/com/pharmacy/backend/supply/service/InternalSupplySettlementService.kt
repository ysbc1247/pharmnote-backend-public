package com.pharmacy.backend.supply.service

import com.pharmacy.backend.auth.repository.AppUserRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableAccountRepository
import com.pharmacy.backend.purchaserequest.repository.SupplierPayableLedgerRepository
import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/** Settlement only: callers retain their own inventory and statement transaction boundaries. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class InternalSupplySettlementService(
    private val appUserRepository: AppUserRepository,
    private val settlementAccountRepository: SupplierPayableAccountRepository,
    private val settlementLedgerRepository: SupplierPayableLedgerRepository,
    private val jpaInsertRepository: JpaInsertRepository,
) {
    fun accountForUpdate(
        tenantId: UUID,
        responsibleUserId: UUID,
        now: Instant,
    ): SupplierPayableAccountEntity {
        appUserRepository.findForUpdateByTenantIdAndId(tenantId, responsibleUserId)
            ?: throw BusinessException(ErrorCode.SALES_REP_NOT_FOUND)
        return settlementAccountRepository.findInternalForUpdateByResponsibleUser(
            tenantId,
            responsibleUserId,
        ) ?: SupplierPayableAccountEntity(
            id = deterministicId("internal-receivable-account:$tenantId:$responsibleUserId"),
            tenantId = tenantId,
            supplierId = null,
            responsibleUserId = responsibleUserId,
            currentPayableAmountCache = BigDecimal.ZERO,
            payableVersion = 0,
            active = true,
            createdAt = now,
            updatedAt = now,
            settlementAccountType = TENANT_INTERNAL_RECEIVABLE,
        ).also(jpaInsertRepository::insert)
    }

    fun append(
        header: InternalSupplyHeaderEntity,
        account: SupplierPayableAccountEntity,
        amountDelta: BigDecimal,
        entryType: String,
        actorUserId: UUID,
        idempotencyKey: String,
        remark: String?,
        occurredAt: Instant,
        reversalOf: UUID? = null,
        shippingFee: BigDecimal? = null,
    ): SupplierPayableLedgerEntity {
        settlementLedgerRepository.findByTenantIdAndSourceInternalSupplyIdAndEntryType(
            header.tenantId,
            header.id,
            entryType,
        )?.let { return it }
        if (!account.active) throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        val previous = account.currentPayableAmountCache
        val balanceAfter = previous.add(amountDelta)
        val sequence = settlementLedgerRepository
            .findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
                header.tenantId,
                account.id,
            )?.ledgerSequenceNo?.plus(1) ?: 1
        account.currentPayableAmountCache = balanceAfter
        account.updatedAt = occurredAt
        return SupplierPayableLedgerEntity(
            id = deterministicId("internal-receivable-ledger:${header.tenantId}:${header.id}:$entryType"),
            tenantId = header.tenantId,
            supplierPayableAccountId = account.id,
            ledgerSequenceNo = sequence,
            effectiveBusinessDate = header.supplyDate,
            entryType = entryType,
            amountDelta = amountDelta,
            balanceAfter = balanceAfter,
            sourcePurchaseTransactionId = null,
            sourceSupplierPaymentId = null,
            reversalOfSupplierPayableLedgerId = reversalOf,
            idempotencyKey = "internal-supply:$idempotencyKey:$entryType",
            createdByUserId = actorUserId,
            createdAt = occurredAt,
            remark = remark,
            settlementLedgerType = TENANT_INTERNAL_RECEIVABLE,
            sourceInternalSupplyId = header.id,
            goodsSettlementAmount = shippingFee?.let { amountDelta.subtract(it) },
            shippingFee = shippingFee,
        ).also(jpaInsertRepository::insert)
    }

    private fun deterministicId(value: String): UUID = UUID.nameUUIDFromBytes(value.toByteArray(Charsets.UTF_8))
    private companion object {
        const val TENANT_INTERNAL_RECEIVABLE = "tenant_internal_receivable"
    }
}
