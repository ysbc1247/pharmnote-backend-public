package com.pharmacy.backend.catalog.repository

import java.util.UUID
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.support.TransactionSynchronizationManager

@Repository
class CatalogMutationLockRepository(private val jdbc: JdbcTemplate) {
    /** Shared by cardinality-changing master commands; business reference safety uses row locks. */
    fun acquire(tenantId: UUID) {
        check(TransactionSynchronizationManager.isActualTransactionActive())
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(? || ':catalog-master-cardinality',0)) IS NULL", Boolean::class.java, tenantId.toString())
    }
}
