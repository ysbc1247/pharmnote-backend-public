package com.pharmacy.backend.supply.repository

import com.pharmacy.backend.supply.entity.InternalSupplyDetailEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface InternalSupplyDetailRepository : JpaRepository<InternalSupplyDetailEntity, UUID> {
    fun deleteAllByTenantIdAndInternalSupplyId(tenantId: UUID, internalSupplyId: UUID)
    fun findAllByTenantIdAndInternalSupplyIdOrderByCreatedAt(
        tenantId: UUID,
        internalSupplyId: UUID,
    ): List<InternalSupplyDetailEntity>

    fun findAllByTenantIdAndInternalSupplyIdInOrderByInternalSupplyIdAscCreatedAtAsc(
        tenantId: UUID,
        internalSupplyIds: Collection<UUID>,
    ): List<InternalSupplyDetailEntity>
}
