package com.pharmacy.backend.inventory.repository

import com.pharmacy.backend.inventory.entity.StockLocationEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface StockLocationRepository : JpaRepository<StockLocationEntity, UUID> {
    fun findAllByTenantIdAndStatus(
        tenantId: UUID,
        status: String,
        pageable: Pageable,
    ): Page<StockLocationEntity>

    fun findByTenantIdAndId(tenantId: UUID, id: UUID): StockLocationEntity?

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<StockLocationEntity>

    fun findByTenantIdAndOwnerUserIdAndLocationTypeAndStatus(
        tenantId: UUID,
        ownerUserId: UUID,
        locationType: String,
        status: String,
    ): StockLocationEntity?

    fun findByTenantIdAndLocationTypeAndStatus(
        tenantId: UUID,
        locationType: String,
        status: String,
    ): StockLocationEntity?
}
