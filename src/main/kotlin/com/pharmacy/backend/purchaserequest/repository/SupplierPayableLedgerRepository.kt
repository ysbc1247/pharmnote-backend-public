package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import jakarta.persistence.LockModeType

interface SupplierPayableLedgerRepository : JpaRepository<SupplierPayableLedgerEntity, UUID> {
    fun findAllByTenantIdAndSourceSupplierPaymentIdIn(
        tenantId: UUID,
        paymentIds: Collection<UUID>,
    ): List<SupplierPayableLedgerEntity>

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): SupplierPayableLedgerEntity?

    fun findByTenantIdAndSourceSupplierPaymentId(
        tenantId: UUID,
        sourceSupplierPaymentId: UUID,
    ): SupplierPayableLedgerEntity?

    fun findByTenantIdAndSourceInternalSupplyIdAndEntryType(
        tenantId: UUID,
        sourceInternalSupplyId: UUID,
        entryType: String,
    ): SupplierPayableLedgerEntity?

    fun findFirstByTenantIdAndSupplierPayableAccountIdOrderByLedgerSequenceNoDesc(
        tenantId: UUID,
        supplierPayableAccountId: UUID,
    ): SupplierPayableLedgerEntity?

    fun findAllByTenantIdAndSupplierPayableAccountId(
        tenantId: UUID,
        supplierPayableAccountId: UUID,
        pageable: Pageable,
    ): Page<SupplierPayableLedgerEntity>

    fun findFirstByTenantIdAndSupplierPayableAccountIdAndEntryType(
        tenantId: UUID,
        supplierPayableAccountId: UUID,
        entryType: String,
    ): SupplierPayableLedgerEntity?

    @Query(
        """
        SELECT ledger FROM SupplierPayableLedgerEntity ledger
        WHERE ledger.tenantId = :tenantId
          AND ledger.supplierPayableAccountId IN :supplierPayableAccountIds
          AND ledger.entryType = 'opening_balance'
        """,
    )
    fun findOpeningBalancesByAccountIds(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierPayableAccountIds") supplierPayableAccountIds: Collection<UUID>,
    ): List<SupplierPayableLedgerEntity>

    @Query(
        value = """
        SELECT
            ledger.supplier_payable_account_id AS supplierPayableAccountId,
            COALESCE(
                SUM(CASE WHEN ledger.entry_type = 'opening_balance' THEN ledger.amount_delta ELSE 0 END),
                0
            ) AS openingBalanceAmount,
            COALESCE(
                SUM(CASE WHEN ledger.entry_type = 'purchase' THEN purchase.gross_purchase_amount ELSE 0 END),
                0
            ) AS totalGrossPurchaseAmount,
            COALESCE(
                SUM(CASE WHEN ledger.entry_type = 'purchase' THEN purchase.return_amount ELSE 0 END),
                0
            ) AS totalReturnAmount,
            MAX(ledger.created_at) AS latestTransactionAt
        FROM supplier_payable_ledger ledger
        LEFT JOIN purchase_transaction_header purchase
          ON purchase.tenant_id = ledger.tenant_id
         AND purchase.purchase_transaction_id = ledger.source_purchase_transaction_id
        WHERE ledger.tenant_id = :tenantId
          AND ledger.supplier_payable_account_id IN (:supplierPayableAccountIds)
        GROUP BY ledger.supplier_payable_account_id
        """,
        nativeQuery = true,
    )
    fun aggregateByAccountIds(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierPayableAccountIds") supplierPayableAccountIds: Collection<UUID>,
    ): List<SupplierPayableLedgerAggregateProjection>

    @Query(
        value = """
        SELECT
            ledger.supplier_payable_account_id AS supplierPayableAccountId,
            COALESCE(
                SUM(CASE WHEN ledger.entry_type = 'opening_balance' THEN ledger.amount_delta ELSE 0 END),
                0
            ) AS openingBalanceAmount,
            COALESCE(
                SUM(CASE
                    WHEN ledger.entry_type = 'purchase'
                     AND ledger.effective_business_date BETWEEN :fromDate AND :toDate
                    THEN purchase.gross_purchase_amount ELSE 0 END),
                0
            ) AS totalGrossPurchaseAmount,
            COALESCE(
                SUM(CASE
                    WHEN ledger.entry_type = 'purchase'
                     AND ledger.effective_business_date BETWEEN :fromDate AND :toDate
                    THEN purchase.return_amount ELSE 0 END),
                0
            ) AS totalReturnAmount,
            MAX(ledger.created_at) AS latestTransactionAt
        FROM supplier_payable_ledger ledger
        LEFT JOIN purchase_transaction_header purchase
          ON purchase.tenant_id = ledger.tenant_id
         AND purchase.purchase_transaction_id = ledger.source_purchase_transaction_id
        WHERE ledger.tenant_id = :tenantId
          AND ledger.supplier_payable_account_id IN (:supplierPayableAccountIds)
        GROUP BY ledger.supplier_payable_account_id
        """,
        nativeQuery = true,
    )
    fun aggregateByAccountIdsAndPeriod(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierPayableAccountIds") supplierPayableAccountIds: Collection<UUID>,
        @Param("fromDate") fromDate: java.time.LocalDate,
        @Param("toDate") toDate: java.time.LocalDate,
    ): List<SupplierPayableLedgerAggregateProjection>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT ledger FROM SupplierPayableLedgerEntity ledger
        WHERE ledger.tenantId = :tenantId
          AND ledger.id IN :ledgerIds
        """,
    )
    fun findAllForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("ledgerIds") ledgerIds: Collection<UUID>,
    ): List<SupplierPayableLedgerEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT ledger FROM SupplierPayableLedgerEntity ledger
        WHERE ledger.tenantId = :tenantId
          AND ledger.supplierPayableAccountId = :supplierPayableAccountId
          AND ledger.entryType IN ('purchase', 'opening_balance')
          AND ledger.amountDelta > 0
        ORDER BY ledger.ledgerSequenceNo ASC
        """,
    )
    fun findAllPaymentTargetsForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierPayableAccountId") supplierPayableAccountId: UUID,
    ): List<SupplierPayableLedgerEntity>
}
