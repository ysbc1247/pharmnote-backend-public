package com.pharmacy.backend.purchase.repository

import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PurchaseTransactionDetailRepository :
    JpaRepository<PurchaseTransactionDetailEntity, UUID> {
    @Query(
        """
        SELECT detail
        FROM PurchaseTransactionDetailEntity detail
        WHERE detail.tenantId = :tenantId
          AND detail.purchaseTransactionId = :purchaseTransactionId
        ORDER BY detail.createdAt ASC, detail.memo ASC, detail.id ASC
        """,
    )
    fun findAllByTenantIdAndPurchaseTransactionIdOrderByCreatedAt(
        @Param("tenantId") tenantId: UUID,
        @Param("purchaseTransactionId") purchaseTransactionId: UUID,
    ): List<PurchaseTransactionDetailEntity>

    @Query(
        """
        SELECT detail
        FROM PurchaseTransactionDetailEntity detail
        WHERE detail.tenantId = :tenantId
          AND detail.purchaseTransactionId IN :purchaseTransactionIds
        ORDER BY detail.purchaseTransactionId ASC,
                 detail.createdAt ASC,
                 detail.memo ASC,
                 detail.id ASC
        """,
    )
    fun findAllByTenantIdAndPurchaseTransactionIdInOrderByPurchaseTransactionIdAscCreatedAtAsc(
        @Param("tenantId") tenantId: UUID,
        @Param("purchaseTransactionIds") purchaseTransactionIds: Collection<UUID>,
    ): List<PurchaseTransactionDetailEntity>
}
