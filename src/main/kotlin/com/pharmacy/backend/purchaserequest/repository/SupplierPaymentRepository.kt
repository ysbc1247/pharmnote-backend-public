package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.SupplierPaymentEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import jakarta.persistence.LockModeType

interface SupplierPaymentRepository : JpaRepository<SupplierPaymentEntity, UUID> {
    fun findAllByTenantIdAndReversalOfSupplierPaymentIdIn(
        tenantId: UUID,
        originalIds: Collection<UUID>,
    ): List<SupplierPaymentEntity>

    fun findAllByTenantIdAndSupplierPayableAccountId(
        tenantId: UUID,
        supplierPayableAccountId: UUID,
        pageable: Pageable,
    ): Page<SupplierPaymentEntity>

    @Query(
        value = """
        SELECT
            payment.supplier_payable_account_id AS supplierPayableAccountId,
            COALESCE(SUM(payment.payment_amount), 0) AS totalPaymentAmount,
            COALESCE(SUM(payment.unapplied_amount_cache), 0) AS availableAdvanceAmount,
            MAX(payment.posted_at) AS latestPaymentAt
        FROM supplier_payment payment
        WHERE payment.tenant_id = :tenantId
          AND payment.status = 'posted'
          AND payment.reversal_of_supplier_payment_id IS NULL
          AND payment.supplier_payable_account_id IN (:supplierPayableAccountIds)
        GROUP BY payment.supplier_payable_account_id
        """,
        nativeQuery = true,
    )
    fun aggregatePostedByAccountIds(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierPayableAccountIds") supplierPayableAccountIds: Collection<UUID>,
    ): List<SupplierPaymentAggregateProjection>

    @Query(
        value = """
        SELECT
            payment.supplier_payable_account_id AS supplierPayableAccountId,
            COALESCE(
                SUM(CASE
                    WHEN payment.payment_date BETWEEN :fromDate AND :toDate
                    THEN payment.payment_amount ELSE 0 END),
                0
            ) AS totalPaymentAmount,
            COALESCE(SUM(payment.unapplied_amount_cache), 0) AS availableAdvanceAmount,
            MAX(payment.posted_at) AS latestPaymentAt
        FROM supplier_payment payment
        WHERE payment.tenant_id = :tenantId
          AND payment.status = 'posted'
          AND payment.reversal_of_supplier_payment_id IS NULL
          AND payment.supplier_payable_account_id IN (:supplierPayableAccountIds)
        GROUP BY payment.supplier_payable_account_id
        """,
        nativeQuery = true,
    )
    fun aggregatePostedByAccountIdsAndPeriod(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierPayableAccountIds") supplierPayableAccountIds: Collection<UUID>,
        @Param("fromDate") fromDate: java.time.LocalDate,
        @Param("toDate") toDate: java.time.LocalDate,
    ): List<SupplierPaymentAggregateProjection>

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): SupplierPaymentEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT payment FROM SupplierPaymentEntity payment
        WHERE payment.tenantId = :tenantId
          AND payment.id IN :paymentIds
        """,
    )
    fun findAllForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("paymentIds") paymentIds: Collection<UUID>,
    ): List<SupplierPaymentEntity>
}
