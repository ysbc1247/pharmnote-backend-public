package com.pharmacy.backend.account.repository

import com.pharmacy.backend.account.entity.AccountProductMappingEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface AccountProductMappingRepository :
    JpaRepository<AccountProductMappingEntity, UUID> {
    fun findByTenantIdAndAccountIdAndProductId(
        tenantId: UUID,
        accountId: UUID,
        productId: UUID,
    ): AccountProductMappingEntity?

    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): AccountProductMappingEntity?

    @Query("""
        SELECT mapping FROM AccountProductMappingEntity mapping
        JOIN ProductEntity product ON product.tenantId = mapping.tenantId AND product.id = mapping.productId
        WHERE mapping.tenantId = :tenantId AND mapping.accountId = :accountId
        ORDER BY mapping.displayOrder, product.name, mapping.id
    """)
    fun findAllForAccountInDisplayOrder(
        @Param("tenantId") tenantId: UUID,
        @Param("accountId") accountId: UUID,
    ): List<AccountProductMappingEntity>

    fun findAllByTenantIdAndAccountIdAndProductIdIn(
        tenantId: UUID,
        accountId: UUID,
        productIds: Collection<UUID>,
    ): List<AccountProductMappingEntity>
}
