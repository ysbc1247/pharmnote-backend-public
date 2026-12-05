package com.pharmacy.backend.supplier.repository

import com.pharmacy.backend.supplier.entity.SupplierEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.repository.query.Param

interface SupplierRepository : JpaRepository<SupplierEntity, UUID> {
    fun findAllByTenantIdAndActiveTrueAndStatusOrderByNameAsc(
        tenantId: UUID,
        status: String,
    ): List<SupplierEntity>

    fun findByTenantIdAndId(tenantId: UUID, id: UUID): SupplierEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT supplier FROM SupplierEntity supplier
        WHERE supplier.tenantId = :tenantId
          AND supplier.id = :supplierId
        """,
    )
    fun findForUpdateByTenantIdAndId(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierId") supplierId: UUID,
    ): SupplierEntity?

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<SupplierEntity>

    @Query("""
        SELECT supplier FROM SupplierEntity supplier
        WHERE supplier.tenantId = :tenantId AND EXISTS (
            SELECT user.id FROM AppUserEntity user WHERE user.tenantId = :tenantId
              AND user.id = :supplierUserId AND user.supplierId = supplier.id AND user.status = 'active'
        )
    """)
    fun findByTenantIdAndSupplierUserId(
        tenantId: UUID,
        supplierUserId: UUID,
    ): SupplierEntity?

    fun findAllByTenantId(tenantId: UUID, pageable: Pageable): Page<SupplierEntity>

    fun findAllByTenantIdAndActiveTrueAndCourierDirectEnabledTrue(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<SupplierEntity>

    @Query("""
        SELECT supplier FROM SupplierEntity supplier
        WHERE supplier.tenantId = :tenantId AND EXISTS (
            SELECT user.id FROM AppUserEntity user WHERE user.tenantId = :tenantId
              AND user.id = :supplierUserId AND user.supplierId = supplier.id AND user.status = 'active'
        )
    """)
    fun findAllByTenantIdAndSupplierUserId(
        tenantId: UUID,
        supplierUserId: UUID,
        pageable: Pageable,
    ): Page<SupplierEntity>

    @Query(
        """
        SELECT supplier
        FROM SupplierEntity supplier
        WHERE supplier.tenantId = :tenantId
          AND (
            LOWER(supplier.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(supplier.code) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun searchAll(
        @Param("tenantId") tenantId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<SupplierEntity>

    @Query(
        """
        SELECT supplier
        FROM SupplierEntity supplier
        WHERE supplier.tenantId = :tenantId
          AND supplier.active = true
          AND supplier.courierDirectEnabled = true
          AND (
            LOWER(supplier.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(supplier.code) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun searchCourierDirect(
        @Param("tenantId") tenantId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<SupplierEntity>

    @Query(
        """
        SELECT supplier
        FROM SupplierEntity supplier
        WHERE supplier.tenantId = :tenantId
          AND EXISTS (SELECT user.id FROM AppUserEntity user WHERE user.tenantId = :tenantId
            AND user.id = :supplierUserId AND user.supplierId = supplier.id AND user.status = 'active')
          AND (
            LOWER(supplier.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(supplier.code) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun searchBySupplierUser(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierUserId") supplierUserId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<SupplierEntity>
}
