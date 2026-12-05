package com.pharmacy.backend.inventory.repository

import com.pharmacy.backend.inventory.entity.StockBalanceEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface StockBalanceRepository : JpaRepository<StockBalanceEntity, UUID> {
    fun findByTenantIdAndStockLocationIdAndProductVariantId(
        tenantId: UUID,
        stockLocationId: UUID,
        productVariantId: UUID,
    ): StockBalanceEntity?

    fun findAllByTenantId(tenantId: UUID, pageable: Pageable): Page<StockBalanceEntity>

    fun findAllByTenantIdAndStockLocationId(
        tenantId: UUID,
        stockLocationId: UUID,
        pageable: Pageable,
    ): Page<StockBalanceEntity>

    fun findAllByTenantIdAndStockLocationId(
        tenantId: UUID,
        stockLocationId: UUID,
    ): List<StockBalanceEntity>

    fun findAllByTenantIdAndStockLocationIdAndProductVariantIdIn(
        tenantId: UUID,
        stockLocationId: UUID,
        productVariantIds: Collection<UUID>,
    ): List<StockBalanceEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT balance
        FROM StockBalanceEntity balance
        WHERE balance.tenantId = :tenantId
          AND balance.stockLocationId = :stockLocationId
          AND balance.productVariantId = :productVariantId
        """,
    )
    fun findForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("stockLocationId") stockLocationId: UUID,
        @Param("productVariantId") productVariantId: UUID,
    ): StockBalanceEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT balance
        FROM StockBalanceEntity balance
        WHERE balance.tenantId = :tenantId
          AND balance.stockLocationId = :stockLocationId
          AND balance.productVariantId IN :productVariantIds
        ORDER BY balance.productVariantId
        """,
    )
    fun findAllForUpdate(
        @Param("tenantId") tenantId: UUID,
        @Param("stockLocationId") stockLocationId: UUID,
        @Param("productVariantIds") productVariantIds: Collection<UUID>,
    ): List<StockBalanceEntity>
}
