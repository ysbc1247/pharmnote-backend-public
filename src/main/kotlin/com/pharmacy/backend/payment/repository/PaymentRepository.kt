package com.pharmacy.backend.payment.repository

import com.pharmacy.backend.payment.entity.PaymentEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PaymentRepository : JpaRepository<PaymentEntity, UUID> {
    @Query(
        """
        SELECT payment FROM PaymentEntity payment
        WHERE payment.tenantId = :tenantId AND payment.accountId = :accountId
          AND payment.status = 'posted' AND payment.primary = true
          AND payment.originalPaymentId IS NULL AND payment.amount > 0
        ORDER BY payment.paidAt DESC, payment.createdAt DESC, payment.id DESC
        """,
    )
    fun findRecentValidReceipts(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        pageable: Pageable,
    ): List<PaymentEntity>

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): PaymentEntity?

    fun findAllByTenantIdAndAccountId(
        tenantId: UUID,
        accountId: UUID,
        pageable: Pageable,
    ): Page<PaymentEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT payment
        FROM PaymentEntity payment
        WHERE payment.tenantId = :tenantId
          AND payment.id = :paymentId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("paymentId") paymentId: UUID,
    ): PaymentEntity?
}
