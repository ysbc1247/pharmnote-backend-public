package com.pharmacy.backend.supplier.repository

import com.pharmacy.backend.supplier.entity.SupplierProductMappingEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface SupplierProductMappingRepository :
    JpaRepository<SupplierProductMappingEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): SupplierProductMappingEntity?

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<SupplierProductMappingEntity>

    fun findByTenantIdAndSupplierIdAndProductId(
        tenantId: UUID,
        supplierId: UUID,
        productId: UUID,
    ): SupplierProductMappingEntity?

    fun findAllByTenantIdAndSupplierIdOrderByCreatedAtDesc(
        tenantId: UUID,
        supplierId: UUID,
    ): List<SupplierProductMappingEntity>

    fun findAllByTenantIdAndSupplierIdInOrderBySupplierIdAscCreatedAtDesc(
        tenantId: UUID,
        supplierIds: Collection<UUID>,
    ): List<SupplierProductMappingEntity>

    @Query(
        """
        SELECT mapping
        FROM SupplierProductMappingEntity mapping
        JOIN SupplierEntity supplier
          ON supplier.tenantId = mapping.tenantId
         AND supplier.id = mapping.supplierId
        WHERE mapping.tenantId = :tenantId
          AND mapping.productId IN :productIds
          AND mapping.active = true
          AND supplier.active = true
        """,
    )
    fun findActiveByProductIds(
        @Param("tenantId") tenantId: UUID,
        @Param("productIds") productIds: Collection<UUID>,
    ): List<SupplierProductMappingEntity>

    @Query(
        """
        SELECT DISTINCT mapping.productId
        FROM SupplierProductMappingEntity mapping
        JOIN SupplierEntity supplier
          ON supplier.tenantId = mapping.tenantId
         AND supplier.id = mapping.supplierId
        WHERE mapping.tenantId = :tenantId
          AND mapping.active = true
          AND supplier.active = true
          AND supplier.warehouseReceiptEnabled = true
          AND (:supplierId IS NULL OR supplier.id = :supplierId)
        """,
    )
    fun findWarehouseReceiptProductIds(
        @Param("tenantId") tenantId: UUID,
        @Param("supplierId") supplierId: UUID?,
    ): List<UUID>
}
