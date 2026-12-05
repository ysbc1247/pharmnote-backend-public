package com.pharmacy.backend.returninspection.repository

import com.pharmacy.backend.returninspection.entity.ReturnInspectionEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ReturnInspectionRepository : JpaRepository<ReturnInspectionEntity, UUID> {
    fun findByTenantIdAndSalesTransactionDetailId(
        tenantId: UUID,
        salesTransactionDetailId: UUID,
    ): ReturnInspectionEntity?

    fun findAllByTenantIdAndSalesTransactionDetailIdIn(
        tenantId: UUID,
        salesTransactionDetailIds: Collection<UUID>,
    ): List<ReturnInspectionEntity>

    fun findAllByTenantIdOrderByCreatedAtDescIdDesc(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<ReturnInspectionEntity>

    @Query(
        value = """
        SELECT inspection.*
        FROM return_inventory_item inspection
        WHERE inspection.tenant_id = :tenantId
          AND inspection.owner_user_id = :salesRepUserId
        ORDER BY inspection.created_at DESC, inspection.return_inventory_id DESC
        """,
        countQuery = """
        SELECT COUNT(*)
        FROM return_inventory_item inspection
        WHERE inspection.tenant_id = :tenantId
          AND inspection.owner_user_id = :salesRepUserId
        """,
        nativeQuery = true,
    )
    fun findAllOwnedBySalesRep(
        @Param("tenantId") tenantId: UUID,
        @Param("salesRepUserId") salesRepUserId: UUID,
        pageable: Pageable,
    ): Page<ReturnInspectionEntity>

    @Query(
        value = """
        SELECT EXISTS (
            SELECT 1
            FROM return_inventory_item inspection
            WHERE inspection.tenant_id = :tenantId
              AND inspection.return_inventory_id = :inspectionId
              AND inspection.owner_user_id = :salesRepUserId
        )
        """,
        nativeQuery = true,
    )
    fun isOwnedBySalesRep(
        @Param("tenantId") tenantId: UUID,
        @Param("inspectionId") inspectionId: UUID,
        @Param("salesRepUserId") salesRepUserId: UUID,
    ): Boolean

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT inspection
        FROM ReturnInspectionEntity inspection
        WHERE inspection.tenantId = :tenantId
          AND inspection.id = :inspectionId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("inspectionId") inspectionId: UUID,
    ): ReturnInspectionEntity?
}
