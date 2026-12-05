package com.pharmacy.backend.schedule.repository

import com.pharmacy.backend.schedule.entity.VisitScheduleEntity
import jakarta.persistence.LockModeType
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface VisitScheduleRepository : JpaRepository<VisitScheduleEntity, UUID> {
    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<VisitScheduleEntity>

    fun findAllByTenantIdAndOwnerUserId(
        tenantId: UUID,
        ownerUserId: UUID,
        pageable: Pageable,
    ): Page<VisitScheduleEntity>

    fun findAllByTenantIdAndScheduledDate(
        tenantId: UUID,
        scheduledDate: LocalDate,
        pageable: Pageable,
    ): Page<VisitScheduleEntity>

    fun findAllByTenantIdAndOwnerUserIdAndScheduledDate(
        tenantId: UUID,
        ownerUserId: UUID,
        scheduledDate: LocalDate,
        pageable: Pageable,
    ): Page<VisitScheduleEntity>

    @Query(
        """
        SELECT schedule
        FROM VisitScheduleEntity schedule
        WHERE schedule.tenantId = :tenantId
          AND (:ownerUserId IS NULL OR schedule.ownerUserId = :ownerUserId)
          AND schedule.scheduledDate >= :fromDate
          AND schedule.scheduledDate <= :toDate
          AND (:status IS NULL OR schedule.status = :status)
        """,
    )
    fun searchSchedules(
        @Param("tenantId") tenantId: UUID,
        @Param("ownerUserId") ownerUserId: UUID?,
        @Param("fromDate") fromDate: LocalDate,
        @Param("toDate") toDate: LocalDate,
        @Param("status") status: String?,
        pageable: Pageable,
    ): Page<VisitScheduleEntity>

    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): VisitScheduleEntity?

    fun findAllByTenantIdAndAccountId(
        tenantId: UUID,
        accountId: UUID,
        pageable: Pageable,
    ): Page<VisitScheduleEntity>

    fun countByTenantIdAndAccountIdAndStatus(
        tenantId: UUID,
        accountId: UUID,
        status: String,
    ): Long

    fun findByTenantIdAndAccountIdAndStatus(
        tenantId: UUID,
        accountId: UUID,
        status: String,
    ): VisitScheduleEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT schedule
        FROM VisitScheduleEntity schedule
        WHERE schedule.tenantId = :tenantId
          AND schedule.id = :scheduleId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("scheduleId") scheduleId: UUID,
    ): VisitScheduleEntity?

    @Modifying
    @Query(
        """
        UPDATE VisitScheduleEntity schedule
        SET schedule.ownerUserId = :toOwnerUserId,
            schedule.updatedAt = :updatedAt
        WHERE schedule.tenantId = :tenantId
          AND schedule.accountId = :accountId
          AND schedule.status = 'scheduled'
        """,
    )
    fun transferScheduledVisit(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
        @Param("toOwnerUserId") toOwnerUserId: UUID,
        @Param("updatedAt") updatedAt: Instant,
    ): Int
}
