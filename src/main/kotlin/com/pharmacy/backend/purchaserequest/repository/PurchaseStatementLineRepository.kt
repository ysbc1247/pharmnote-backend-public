package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementLineEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface PurchaseStatementLineRepository : JpaRepository<PurchaseStatementLineEntity, UUID> {
    fun findAllByTenantIdAndPurchaseStatementIdOrderByLineNoAsc(
        tenantId: UUID,
        purchaseStatementId: UUID,
    ): List<PurchaseStatementLineEntity>
}
