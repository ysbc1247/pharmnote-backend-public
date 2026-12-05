package com.pharmacy.backend.inventory.repository

import com.pharmacy.backend.inventory.entity.InventoryMovementEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface InventoryMovementRepository : JpaRepository<InventoryMovementEntity, UUID> {
    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): InventoryMovementEntity?

    fun findAllByTenantId(
        tenantId: UUID,
        pageable: Pageable,
    ): Page<InventoryMovementEntity>

    fun findAllByTenantIdAndStockLocationId(
        tenantId: UUID,
        stockLocationId: UUID,
        pageable: Pageable,
    ): Page<InventoryMovementEntity>

    @Query(
        """
        SELECT DISTINCT movement.productVariantId
        FROM InventoryMovementEntity movement
        WHERE movement.tenantId = :tenantId
          AND movement.stockLocationId = :stockLocationId
        """,
    )
    fun findDistinctProductVariantIds(
        @Param("tenantId") tenantId: UUID,
        @Param("stockLocationId") stockLocationId: UUID,
    ): List<UUID>
}
