package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface PurchaseStatementRepository : JpaRepository<PurchaseStatementEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): PurchaseStatementEntity?

    fun findFirstByTenantIdAndPurchaseRequestHeaderIdOrderByVersionNoDesc(
        tenantId: UUID,
        purchaseRequestHeaderId: UUID,
    ): PurchaseStatementEntity?

    fun findFirstByTenantIdAndPurchaseTransactionIdOrderByVersionNoDesc(
        tenantId: UUID,
        purchaseTransactionId: UUID,
    ): PurchaseStatementEntity?

    fun findFirstByTenantIdAndStatementNoOrderByVersionNoDesc(
        tenantId: UUID,
        statementNo: String,
    ): PurchaseStatementEntity?

    fun findFirstByTenantIdAndPurchaseRequestHeaderIdAndStatementStatusOrderByVersionNoDesc(
        tenantId: UUID,
        purchaseRequestHeaderId: UUID,
        statementStatus: String,
    ): PurchaseStatementEntity?

    fun findAllByTenantIdAndSourceCourierShipmentIdOrderByStatementTypeCodeAsc(
        tenantId: UUID,
        sourceCourierShipmentId: UUID,
    ): List<PurchaseStatementEntity>

    fun findFirstByTenantIdAndSourceInternalSupplyIdOrderByVersionNoDesc(
        tenantId: UUID,
        sourceInternalSupplyId: UUID,
    ): PurchaseStatementEntity?

    fun findFirstByTenantIdAndSourceSalesTransactionIdAndStatementTypeCodeOrderByVersionNoDesc(
        tenantId: UUID,
        sourceSalesTransactionId: UUID,
        statementTypeCode: String,
    ): PurchaseStatementEntity?
}
