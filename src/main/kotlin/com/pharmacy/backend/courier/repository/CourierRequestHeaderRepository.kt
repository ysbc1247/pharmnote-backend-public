package com.pharmacy.backend.courier.repository

import com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity
import jakarta.persistence.LockModeType
import java.time.Instant
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface CourierRequestHeaderRepository :
    JpaRepository<CourierRequestHeaderEntity, UUID> {
    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): CourierRequestHeaderEntity?

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): CourierRequestHeaderEntity?

    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<CourierRequestHeaderEntity>

    fun findAllByTenantIdAndSalesRepUserId(
        tenantId: UUID,
        salesRepUserId: UUID,
        pageable: Pageable,
    ): Page<CourierRequestHeaderEntity>

    fun findAllByTenantIdAndSupplierId(
        tenantId: UUID,
        supplierId: UUID,
        pageable: Pageable,
    ): Page<CourierRequestHeaderEntity>

    @Query("""SELECT request FROM CourierRequestHeaderEntity request
        WHERE request.tenantId = :tenantId
          AND (:actorId IS NULL OR request.salesRepUserId = :actorId)
          AND (:supplierId IS NULL OR request.supplierId = :supplierId)
          AND (:accountId IS NULL OR request.accountId = :accountId)""")
    fun findScopedPage(tenantId: UUID, actorId: UUID?, supplierId: UUID?, accountId: UUID?, pageable: Pageable): Page<CourierRequestHeaderEntity>

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<CourierRequestHeaderEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT request
        FROM CourierRequestHeaderEntity request
        WHERE request.tenantId = :tenantId
          AND request.id = :requestId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("requestId") requestId: UUID,
    ): CourierRequestHeaderEntity?
}
