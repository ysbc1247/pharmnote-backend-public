package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.entity.PackUnitEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface PackUnitRepository : JpaRepository<PackUnitEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): PackUnitEntity?

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<PackUnitEntity>

    fun findAllByTenantIdAndProductVariantIdOrderByConversionQuantity(
        tenantId: UUID,
        productVariantId: UUID,
    ): List<PackUnitEntity>

    fun findAllByTenantIdAndProductVariantIdInOrderByProductVariantIdAscConversionQuantityAsc(
        tenantId: UUID,
        productVariantIds: Collection<UUID>,
    ): List<PackUnitEntity>
}
