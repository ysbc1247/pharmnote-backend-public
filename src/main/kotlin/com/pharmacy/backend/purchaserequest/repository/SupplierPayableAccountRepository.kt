package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface SupplierPayableAccountRepository : JpaRepository<SupplierPayableAccountEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): SupplierPayableAccountEntity?

    fun findByTenantIdAndIdAndSettlementAccountType(
        tenantId: UUID,
        id: UUID,
        settlementAccountType: String,
    ): SupplierPayableAccountEntity?

    fun findAllByTenantIdAndSettlementAccountType(
        tenantId: UUID,
        settlementAccountType: String,
        pageable: Pageable,
    ): Page<SupplierPayableAccountEntity>

    fun findByTenantIdAndSupplierIdAndResponsibleUserId(
        tenantId: UUID,
        supplierId: UUID,
        responsibleUserId: UUID,
    ): SupplierPayableAccountEntity?

    fun findByTenantIdAndResponsibleUserIdAndSettlementAccountType(
        tenantId: UUID,
        responsibleUserId: UUID,
        settlementAccountType: String,
    ): SupplierPayableAccountEntity?

    fun findAllByTenantIdAndResponsibleUserIdAndSettlementAccountType(
        tenantId: UUID,
        responsibleUserId: UUID,
        settlementAccountType: String,
        pageable: Pageable,
    ): Page<SupplierPayableAccountEntity>

    fun findAllByTenantIdAndSupplierId(
        tenantId: UUID,
        supplierId: UUID,
        pageable: Pageable,
    ): Page<SupplierPayableAccountEntity>

    fun findAllByTenantIdAndSettlementAccountTypeOrderByUpdatedAtDesc(
        tenantId: UUID,
        settlementAccountType: String,
        pageable: Pageable,
    ): Page<SupplierPayableAccountEntity>

    fun findAllByTenantIdAndSupplierIdAndResponsibleUserIdIn(
        tenantId: UUID,
        supplierId: UUID,
        responsibleUserIds: Collection<UUID>,
    ): List<SupplierPayableAccountEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT payable
        FROM SupplierPayableAccountEntity payable
        WHERE payable.tenantId = :tenantId
          AND payable.id = :payableAccountId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("payableAccountId") payableAccountId: UUID,
    ): SupplierPayableAccountEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT payable
        FROM SupplierPayableAccountEntity payable
        WHERE payable.tenantId = :tenantId
          AND payable.supplierId = :supplierId
          AND payable.responsibleUserId = :responsibleUserId
          AND payable.settlementAccountType = 'external_supplier_payable'
        """,
    )
    fun findForUpdateBySupplierAndResponsibleUser(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierId") supplierId: UUID,
        @Param("responsibleUserId") responsibleUserId: UUID,
    ): SupplierPayableAccountEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT payable
        FROM SupplierPayableAccountEntity payable
        WHERE payable.tenantId = :tenantId
          AND payable.responsibleUserId = :responsibleUserId
          AND payable.settlementAccountType = 'tenant_internal_receivable'
        """,
    )
    fun findInternalForUpdateByResponsibleUser(
        @Param("tenantId") tenantId: UUID,
        @Param("responsibleUserId") responsibleUserId: UUID,
    ): SupplierPayableAccountEntity?
}
