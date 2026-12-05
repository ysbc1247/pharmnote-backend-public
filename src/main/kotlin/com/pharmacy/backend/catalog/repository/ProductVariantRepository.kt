package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import jakarta.persistence.LockModeType

interface ProductVariantRepository : JpaRepository<ProductVariantEntity, UUID> {
    fun findAllByTenantIdAndActiveTrueOrderByDisplayOrderAsc(tenantId: UUID): List<ProductVariantEntity>
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): ProductVariantEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ProductVariantEntity v where v.tenantId = :tenantId and v.id = :id")
    fun findForUpdate(tenantId: UUID, id: UUID): ProductVariantEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ProductVariantEntity v where v.tenantId = :tenantId and v.id in :ids order by v.id")
    fun findAllForEntryUpdate(tenantId: UUID, ids: Collection<UUID>): List<ProductVariantEntity>

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<ProductVariantEntity>

    fun findAllByTenantIdAndProductIdOrderByDisplayName(
        tenantId: UUID,
        productId: UUID,
    ): List<ProductVariantEntity>

    fun findAllByTenantIdAndProductIdInOrderByProductIdAscDisplayNameAsc(
        tenantId: UUID,
        productIds: Collection<UUID>,
    ): List<ProductVariantEntity>

    fun findAllByTenantIdAndProductIdInAndActiveTrueOrderByProductIdAscDisplayOrderAsc(
        tenantId: UUID,
        productIds: Collection<UUID>,
    ): List<ProductVariantEntity>
}
