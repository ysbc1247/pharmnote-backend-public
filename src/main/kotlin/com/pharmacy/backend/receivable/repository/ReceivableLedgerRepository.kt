package com.pharmacy.backend.receivable.repository

import com.pharmacy.backend.receivable.entity.ReceivableLedgerEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ReceivableLedgerRepository : JpaRepository<ReceivableLedgerEntity, UUID> {
    @Query(
        value = """
        SELECT pg_advisory_xact_lock(
            hashtextextended(CAST(:tenantId AS text) || ':' || :idempotencyKey, 0)
        ) IS NULL
        """,
        nativeQuery = true,
    )
    fun acquireIdempotencyLock(
        @Param("tenantId") tenantId: UUID,
        @Param("idempotencyKey") idempotencyKey: String,
    ): Boolean

    @Query(
        """
        SELECT COALESCE(MAX(ledger.ledgerSequenceNo), 0)
        FROM ReceivableLedgerEntity ledger
        WHERE ledger.tenantId = :tenantId
          AND ledger.accountId = :accountId
        """,
    )
    fun findMaxLedgerSequenceNo(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
    ): Int

    @Query(
        """
        SELECT ledger
        FROM ReceivableLedgerEntity ledger
        WHERE ledger.tenantId = :tenantId
          AND ledger.accountId = :accountId
          AND ledger.entryType = 'migration_balance'
          AND ledger.sourceType = 'migration'
          AND NOT EXISTS (
              SELECT reversal.id
              FROM ReceivableLedgerEntity reversal
              WHERE reversal.tenantId = ledger.tenantId
                AND reversal.reversalOfReceivableId = ledger.id
          )
        ORDER BY ledger.ledgerSequenceNo ASC, ledger.id ASC
        """,
    )
    fun findValidInitialReceivables(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
    ): List<ReceivableLedgerEntity>

    @Query(
        value = """
        SELECT EXISTS (
            SELECT 1
            FROM receivable_ledger ledger
            WHERE ledger.tenant_id = :tenantId
              AND ledger.account_id = :accountId
              AND (
                  ledger.entry_type IN ('sale', 'payment', 'return_credit')
                  OR ledger.source_type IN ('sales_transaction', 'payment')
              )
        )
        """,
        nativeQuery = true,
    )
    fun existsOperationalLedger(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
    ): Boolean

    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): ReceivableLedgerEntity?

    fun findByTenantIdAndPaymentId(
        tenantId: UUID,
        paymentId: UUID,
    ): ReceivableLedgerEntity?

    fun findAllByTenantIdAndPaymentIdIn(
        tenantId: UUID,
        paymentIds: Collection<UUID>,
    ): List<ReceivableLedgerEntity>

    fun findByTenantIdAndSalesTransactionIdAndEntryType(
        tenantId: UUID,
        salesTransactionId: UUID,
        entryType: String,
    ): ReceivableLedgerEntity?

    fun findAllByTenantIdAndAccountId(
        tenantId: UUID,
        accountId: UUID,
        pageable: Pageable,
    ): Page<ReceivableLedgerEntity>
}
