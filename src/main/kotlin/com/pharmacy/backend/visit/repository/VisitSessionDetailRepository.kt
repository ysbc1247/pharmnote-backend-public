package com.pharmacy.backend.visit.repository

import com.pharmacy.backend.visit.entity.VisitSessionDetailEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface VisitSessionDetailRepository : JpaRepository<VisitSessionDetailEntity, UUID> {
    fun findByTenantIdAndVisitSessionIdAndProductVariantIdAndLineType(
        tenantId: UUID,
        visitSessionId: UUID,
        productVariantId: UUID,
        lineType: String,
    ): VisitSessionDetailEntity?

    fun findAllByTenantIdAndVisitSessionIdOrderByCreatedAt(
        tenantId: UUID,
        visitSessionId: UUID,
    ): List<VisitSessionDetailEntity>

    fun findAllByTenantIdAndVisitSessionIdInOrderByVisitSessionIdAscCreatedAtAsc(
        tenantId: UUID,
        visitSessionIds: Collection<UUID>,
    ): List<VisitSessionDetailEntity>
}
