package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.SupplierPaymentApplicationEntity
import java.math.BigDecimal
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface SupplierPaymentApplicationRepository :
    JpaRepository<SupplierPaymentApplicationEntity, UUID> {
    @Query(
        value = """
        SELECT target_supplier_payable_ledger_id AS targetId,
               SUM(CASE WHEN application_type='application' THEN applied_amount ELSE -applied_amount END) AS appliedAmount
        FROM supplier_payment_application
        WHERE tenant_id=:tenantId AND target_supplier_payable_ledger_id IN (:targetIds)
        GROUP BY target_supplier_payable_ledger_id
        """, nativeQuery = true,
    )
    fun sumAppliedToTargets(
        @Param("tenantId") tenantId: UUID,
        @Param("targetIds") targetIds: Collection<UUID>,
    ): List<SupplierPaymentTargetAppliedProjection>

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): SupplierPaymentApplicationEntity?

    fun findAllByTenantIdAndApplicationBatchIdOrderBySourceSelectionSequenceNoAscTargetSelectionSequenceNoAsc(
        tenantId: UUID,
        applicationBatchId: UUID,
    ): List<SupplierPaymentApplicationEntity>

    fun findAllByTenantIdAndTargetSupplierPayableLedgerIdIn(
        tenantId: UUID,
        targetSupplierPayableLedgerIds: Collection<UUID>,
    ): List<SupplierPaymentApplicationEntity>

    fun findAllByTenantIdAndSupplierPaymentIdInOrderBySourceSelectionSequenceNoAscTargetSelectionSequenceNoAsc(
        tenantId: UUID,
        supplierPaymentIds: Collection<UUID>,
    ): List<SupplierPaymentApplicationEntity>

    @Query(
        value = """
        SELECT COALESCE(SUM(
            CASE WHEN application_type = 'application' THEN applied_amount ELSE -applied_amount END
        ), 0)
        FROM supplier_payment_application
        WHERE tenant_id = :tenantId
          AND target_supplier_payable_ledger_id = :ledgerId
        """,
        nativeQuery = true,
    )
    fun sumAppliedToTarget(
        @Param("tenantId") tenantId: UUID,
        @Param("ledgerId") ledgerId: UUID,
    ): BigDecimal
}

interface SupplierPaymentTargetAppliedProjection {
    fun getTargetId(): UUID
    fun getAppliedAmount(): BigDecimal
}
