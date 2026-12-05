package com.pharmacy.backend.accounttransfer.repository

import com.pharmacy.backend.accounttransfer.entity.AccountTransferEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface AccountTransferRepository : JpaRepository<AccountTransferEntity, UUID> {
    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): AccountTransferEntity?

    fun findAllByTenantIdAndAccountId(
        tenantId: UUID,
        accountId: UUID,
        pageable: Pageable,
    ): Page<AccountTransferEntity>
}
