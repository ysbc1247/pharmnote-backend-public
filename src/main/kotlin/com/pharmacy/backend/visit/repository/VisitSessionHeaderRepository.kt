package com.pharmacy.backend.visit.repository

import com.pharmacy.backend.visit.entity.VisitSessionHeaderEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import java.time.Instant
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface VisitSessionHeaderRepository : JpaRepository<VisitSessionHeaderEntity, UUID> {
    fun existsByTenantIdAndAccountIdAndStatusIn(
        tenantId: UUID,
        accountId: UUID,
        statuses: Collection<String>,
    ): Boolean

    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): VisitSessionHeaderEntity?

    fun findFirstByTenantIdAndAccountIdAndSalesRepUserIdAndStatusOrderByStartedAtDesc(
        tenantId: UUID,
        accountId: UUID,
        salesRepUserId: UUID,
        status: String,
    ): VisitSessionHeaderEntity?

    fun findAllByTenantIdAndSalesRepUserIdAndStatusOrderByLastSavedAtDesc(
        tenantId: UUID,
        salesRepUserId: UUID,
        status: String,
    ): List<VisitSessionHeaderEntity>

    @Query(
        """
        SELECT session
        FROM VisitSessionHeaderEntity session
        WHERE session.tenantId = :tenantId
          AND session.salesRepUserId = :salesRepUserId
          AND session.status = 'completed'
          AND session.finalizedAt >= :fromInstant
          AND session.finalizedAt < :toInstant
        """,
    )
    fun findFinalizedBySalesRepresentative(
        @Param("tenantId") tenantId: UUID,
        @Param("salesRepUserId") salesRepUserId: UUID,
        @Param("fromInstant") fromInstant: Instant,
        @Param("toInstant") toInstant: Instant,
        pageable: Pageable,
    ): Page<VisitSessionHeaderEntity>

    @Query(
        """
        SELECT session
        FROM VisitSessionHeaderEntity session
        WHERE session.tenantId = :tenantId
          AND session.accountId = :accountId
          AND session.status = 'completed'
          AND session.finalizedAt >= :fromInstant
          AND session.finalizedAt < :toInstant
        """,
    )
    fun findFinalizedByAccount(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("fromInstant") fromInstant: Instant,
        @Param("toInstant") toInstant: Instant,
        pageable: Pageable,
    ): Page<VisitSessionHeaderEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT session
        FROM VisitSessionHeaderEntity session
        WHERE session.tenantId = :tenantId
          AND session.id = :sessionId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("sessionId") sessionId: UUID,
    ): VisitSessionHeaderEntity?
}
