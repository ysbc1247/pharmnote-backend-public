package com.pharmacy.backend.sales.repository

import com.pharmacy.backend.sales.entity.SalesTransactionHeaderEntity
import jakarta.persistence.LockModeType
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface SalesTransactionHeaderRepository :
    JpaRepository<SalesTransactionHeaderEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): SalesTransactionHeaderEntity?
    fun findAllByTenantIdAndIdIn(tenantId: UUID, ids: Collection<UUID>): List<SalesTransactionHeaderEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM SalesTransactionHeaderEntity h WHERE h.tenantId = :tenantId AND h.id IN :ids ORDER BY h.id")
    fun findAllForUpdate(tenantId: UUID, ids: Collection<UUID>): List<SalesTransactionHeaderEntity>

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): SalesTransactionHeaderEntity?

    fun findByTenantIdAndCourierShipmentId(
        tenantId: UUID,
        courierShipmentId: UUID,
    ): SalesTransactionHeaderEntity?

    fun findAllByTenantIdAndAccountIdAndStatusNot(
        tenantId: UUID,
        accountId: UUID,
        status: String,
        pageable: Pageable,
    ): Page<SalesTransactionHeaderEntity>

    @Query("""SELECT h FROM SalesTransactionHeaderEntity h
        WHERE h.tenantId = :tenantId AND h.salesRepUserId = :salesRepUserId
          AND h.salesChannel = 'vehicle_courier' AND h.status = 'posted'
          AND (:accountId IS NULL OR h.accountId = :accountId)
          AND h.transactionType = 'sale' AND h.originalTransactionId IS NULL
          AND h.visitSessionId IS NULL AND h.courierShipmentId IS NULL
        ORDER BY h.postedAt DESC NULLS LAST, h.id DESC""")
    fun findVehicleCourierHistory(
        tenantId: UUID,
        salesRepUserId: UUID,
        accountId: UUID?,
        pageable: Pageable,
    ): Page<SalesTransactionHeaderEntity>

    fun findAllByTenantIdAndVisitSessionIdOrderByTransactionAt(
        tenantId: UUID,
        visitSessionId: UUID,
    ): List<SalesTransactionHeaderEntity>

    @Query("""SELECT h FROM SalesTransactionHeaderEntity h
        WHERE h.tenantId = :tenantId AND h.salesChannel = 'manual'
          AND h.originalTransactionId IS NULL
          AND (:status = '' OR h.status = :status)
          AND (:accountId IS NULL OR h.accountId = :accountId)""")
    fun findManualPage(tenantId: UUID, status: String, accountId: UUID?, pageable: Pageable): Page<SalesTransactionHeaderEntity>

    @Query(
        value = """
        SELECT COALESCE(SUM(
            (CASE WHEN reversal_of_sales_transaction_id IS NULL THEN 1 ELSE -1 END)
                * net_sales_amount
        ), 0)
        FROM sales_transaction_header
        WHERE tenant_id = :tenantId
          AND account_id = :accountId
          AND sales_transaction_date >= CAST(:fromInstant AS date)
          AND sales_transaction_date < CAST(:toInstant AS date)
          AND status IN ('posted', 'reversed')
          AND sales_transaction_type IN ('sale', 'sale_return', 'return')
        """,
        nativeQuery = true,
    )
    fun sumNetSales(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("fromInstant") fromInstant: Instant,
        @Param("toInstant") toInstant: Instant,
    ): BigDecimal

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT transaction
        FROM SalesTransactionHeaderEntity transaction
        WHERE transaction.tenantId = :tenantId
          AND transaction.id = :transactionId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("transactionId") transactionId: UUID,
    ): SalesTransactionHeaderEntity?
}
