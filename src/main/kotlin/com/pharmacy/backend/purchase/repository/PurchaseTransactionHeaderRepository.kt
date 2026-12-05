package com.pharmacy.backend.purchase.repository

import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PurchaseTransactionHeaderRepository :
    JpaRepository<PurchaseTransactionHeaderEntity, UUID> {
    fun findByTenantIdAndOriginalTransactionId(tenantId: UUID, originalTransactionId: UUID): PurchaseTransactionHeaderEntity?

    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): PurchaseTransactionHeaderEntity?

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): PurchaseTransactionHeaderEntity?

    fun findByTenantIdAndCourierShipmentId(
        tenantId: UUID,
        courierShipmentId: UUID,
    ): PurchaseTransactionHeaderEntity?

    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<PurchaseTransactionHeaderEntity>

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<PurchaseTransactionHeaderEntity>

    fun findAllByTenantIdAndPurchaseTypeAndPurchaserUserIdAndPurchaseRequestHeaderIdIsNull(
        tenantId: UUID,
        purchaseType: String,
        purchaserUserId: UUID,
        pageable: Pageable,
    ): Page<PurchaseTransactionHeaderEntity>

    fun findByTenantIdAndIdAndPurchaseTypeAndPurchaserUserIdAndPurchaseRequestHeaderIdIsNull(
        tenantId: UUID,
        id: UUID,
        purchaseType: String,
        purchaserUserId: UUID,
    ): PurchaseTransactionHeaderEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT purchase
        FROM PurchaseTransactionHeaderEntity purchase
        WHERE purchase.tenantId = :tenantId
          AND purchase.id = :purchaseId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("purchaseId") purchaseId: UUID,
    ): PurchaseTransactionHeaderEntity?
}
