package com.pharmacy.backend.supply.repository

import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface InternalSupplyHeaderRepository :
    JpaRepository<InternalSupplyHeaderEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): InternalSupplyHeaderEntity?

    fun findByTenantIdAndSourceCourierShipmentId(
        tenantId: UUID,
        sourceCourierShipmentId: UUID,
    ): InternalSupplyHeaderEntity?
    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): InternalSupplyHeaderEntity?

    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<InternalSupplyHeaderEntity>

    @Query(
        """
        SELECT supply
        FROM InternalSupplyHeaderEntity supply
        WHERE supply.tenantId = :tenantId
          AND (
            supply.fromStockLocationId = :locationId
            OR supply.toStockLocationId = :locationId
          )
        """,
    )
    fun findAllByLocation(
        @Param("tenantId") tenantId: UUID,
        @Param("locationId") locationId: UUID,
        pageable: Pageable,
    ): Page<InternalSupplyHeaderEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT supply
        FROM InternalSupplyHeaderEntity supply
        WHERE supply.tenantId = :tenantId
          AND supply.id = :supplyId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("supplyId") supplyId: UUID,
    ): InternalSupplyHeaderEntity?
}
