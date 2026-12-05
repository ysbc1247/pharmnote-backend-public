package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementPrintLogEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PurchaseStatementPrintLogRepository :
    JpaRepository<PurchaseStatementPrintLogEntity, UUID> {
    @Query(
        """
        SELECT COALESCE(MAX(log.printSequenceNo), 0)
        FROM PurchaseStatementPrintLogEntity log
        WHERE log.tenantId = :tenantId
          AND log.purchaseStatementId = :statementId
          AND log.copyType = :copyType
        """,
    )
    fun findMaxSequence(
        @Param("tenantId") tenantId: UUID,
        @Param("statementId") statementId: UUID,
        @Param("copyType") copyType: String,
    ): Int
}
