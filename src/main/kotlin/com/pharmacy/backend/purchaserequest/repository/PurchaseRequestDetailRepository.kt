package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestDetailEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface PurchaseRequestDetailRepository : JpaRepository<PurchaseRequestDetailEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): PurchaseRequestDetailEntity?

    fun findAllByTenantIdAndPurchaseRequestHeaderIdOrderByDisplayOrderAscLineNoAsc(
        tenantId: UUID,
        purchaseRequestHeaderId: UUID,
    ): List<PurchaseRequestDetailEntity>

    fun findAllByTenantIdAndPurchaseRequestHeaderIdInOrderByPurchaseRequestHeaderIdAscDisplayOrderAscLineNoAsc(
        tenantId: UUID,
        purchaseRequestHeaderIds: Collection<UUID>,
    ): List<PurchaseRequestDetailEntity>

    fun deleteAllByTenantIdAndPurchaseRequestHeaderId(
        tenantId: UUID,
        purchaseRequestHeaderId: UUID,
    )
}
