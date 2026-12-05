package com.pharmacy.backend.courier.repository

import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface CourierRequestDetailRepository :
    JpaRepository<CourierRequestDetailEntity, UUID> {
    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): CourierRequestDetailEntity?

    fun findAllByTenantIdAndCourierRequestIdAndActiveTrueOrderByCreatedAt(tenantId: UUID, courierRequestId: UUID): List<CourierRequestDetailEntity>
    fun findAllByTenantIdAndCourierRequestIdInAndActiveTrueOrderByCourierRequestIdAscCreatedAtAsc(tenantId: UUID, courierRequestIds: Collection<UUID>): List<CourierRequestDetailEntity>

    fun findAllByTenantIdAndCourierRequestIdOrderByCreatedAt(
        tenantId: UUID,
        courierRequestId: UUID,
    ): List<CourierRequestDetailEntity>

    fun findAllByTenantIdAndCourierRequestIdInOrderByCourierRequestIdAscCreatedAtAsc(
        tenantId: UUID,
        courierRequestIds: Collection<UUID>,
    ): List<CourierRequestDetailEntity>

    @Query(
        """
        SELECT detail
        FROM CourierRequestDetailEntity detail, CourierRequestHeaderEntity request
        WHERE detail.tenantId = :tenantId
          AND request.tenantId = detail.tenantId
          AND request.id = detail.courierRequestId
          AND detail.active = true
          AND detail.shortageQuantity > 0
        """,
    )
    fun findUnshippedForAdmin(
        @Param("tenantId") tenantId: UUID,
        pageable: Pageable,
    ): Page<CourierRequestDetailEntity>

    @Query(
        """
        SELECT detail
        FROM CourierRequestDetailEntity detail, CourierRequestHeaderEntity request
        WHERE detail.tenantId = :tenantId
          AND request.tenantId = detail.tenantId
          AND request.id = detail.courierRequestId
          AND request.salesRepUserId = :salesRepUserId
          AND detail.active = true
          AND detail.shortageQuantity > 0
        """,
    )
    fun findUnshippedForSalesRep(
        @Param("tenantId") tenantId: UUID,
        @Param("salesRepUserId") salesRepUserId: UUID,
        pageable: Pageable,
    ): Page<CourierRequestDetailEntity>

    @Query(
        """
        SELECT detail
        FROM CourierRequestDetailEntity detail, CourierRequestHeaderEntity request
        WHERE detail.tenantId = :tenantId
          AND request.tenantId = detail.tenantId
          AND request.id = detail.courierRequestId
          AND request.supplierId = :supplierId
          AND detail.active = true
          AND detail.shortageQuantity > 0
        """,
    )
    fun findUnshippedForSupplier(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierId") supplierId: UUID,
        pageable: Pageable,
    ): Page<CourierRequestDetailEntity>
}
