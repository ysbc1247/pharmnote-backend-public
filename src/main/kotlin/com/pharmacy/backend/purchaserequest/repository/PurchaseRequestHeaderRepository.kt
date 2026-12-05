package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestHeaderEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PurchaseRequestHeaderRepository : JpaRepository<PurchaseRequestHeaderEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): PurchaseRequestHeaderEntity?

    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<PurchaseRequestHeaderEntity>

    fun findAllByTenantIdAndStatusIn(
        tenantId: UUID,
        statuses: Collection<String>,
        pageable: Pageable,
    ): Page<PurchaseRequestHeaderEntity>

    fun findAllByTenantIdAndRequesterUserId(
        tenantId: UUID,
        requesterUserId: UUID,
        pageable: Pageable,
    ): Page<PurchaseRequestHeaderEntity>

    fun findAllByTenantIdAndRequesterUserIdAndStatusIn(
        tenantId: UUID,
        requesterUserId: UUID,
        statuses: Collection<String>,
        pageable: Pageable,
    ): Page<PurchaseRequestHeaderEntity>

    fun findAllByTenantIdAndSupplierId(
        tenantId: UUID,
        supplierId: UUID,
        pageable: Pageable,
    ): Page<PurchaseRequestHeaderEntity>

    fun findAllByTenantIdAndSupplierIdAndStatusIn(
        tenantId: UUID,
        supplierId: UUID,
        statuses: Collection<String>,
        pageable: Pageable,
    ): Page<PurchaseRequestHeaderEntity>

    fun countByTenantIdAndSupplierIdAndStatus(
        tenantId: UUID,
        supplierId: UUID,
        status: String,
    ): Long

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT request
        FROM PurchaseRequestHeaderEntity request
        WHERE request.tenantId = :tenantId
          AND request.id = :requestId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("requestId") requestId: UUID,
    ): PurchaseRequestHeaderEntity?
}
