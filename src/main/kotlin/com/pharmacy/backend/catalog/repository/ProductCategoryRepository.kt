package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.entity.ProductCategoryEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface ProductCategoryRepository : JpaRepository<ProductCategoryEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): ProductCategoryEntity?
    fun findAllByTenantIdOrderByNameAsc(tenantId: UUID): List<ProductCategoryEntity>
    fun findAllByTenantIdAndActiveOrderByNameAsc(
        tenantId: UUID,
        active: Boolean,
    ): List<ProductCategoryEntity>
    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<ProductCategoryEntity>
}
