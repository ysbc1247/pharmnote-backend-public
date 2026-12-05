package com.pharmacy.backend.order.repository

import com.pharmacy.backend.order.entity.OrderRequestEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.repository.query.Param

interface OrderRequestRepository : JpaRepository<OrderRequestEntity, UUID> {
    @Modifying
    @Query(
        """
        UPDATE OrderRequestEntity request
        SET request.currentOwnerUserId = :toOwnerUserId,
            request.updatedAt = :updatedAt
        WHERE request.tenantId = :tenantId
          AND request.accountId = :accountId
          AND request.status IN ('open', 'partially_fulfilled')
          AND request.fulfilledQuantity < request.requestedQuantity
        """,
    )
    fun transferOpenResponsibility(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("toOwnerUserId") toOwnerUserId: UUID,
        @Param("updatedAt") updatedAt: java.time.Instant,
    ): Int

    fun findAllByTenantIdAndAccountId(
        tenantId: UUID,
        accountId: UUID,
        pageable: Pageable,
    ): Page<OrderRequestEntity>

    fun countByTenantIdAndAccountIdAndStatusIn(
        tenantId: UUID,
        accountId: UUID,
        statuses: Collection<String>,
    ): Long

    fun findAllByTenantIdAndVisitSessionId(
        tenantId: UUID,
        visitSessionId: UUID,
    ): List<OrderRequestEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT request
        FROM OrderRequestEntity request
        WHERE request.tenantId = :tenantId
          AND request.id = :requestId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("requestId") requestId: UUID,
    ): OrderRequestEntity?
}
