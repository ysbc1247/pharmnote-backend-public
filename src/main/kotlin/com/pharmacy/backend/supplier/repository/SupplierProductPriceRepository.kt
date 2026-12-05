package com.pharmacy.backend.supplier.repository

import com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity
import java.util.UUID
import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface SupplierProductPriceRepository :
    JpaRepository<SupplierProductPriceEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): SupplierProductPriceEntity?

    fun findAllByTenantIdAndSupplierProductMappingIdOrderByEffectiveFromDesc(
        tenantId: UUID,
        supplierProductMappingId: UUID,
    ): List<SupplierProductPriceEntity>

    fun findAllByTenantIdAndSupplierProductMappingIdInOrderBySupplierProductMappingIdAscEffectiveFromDesc(
        tenantId: UUID,
        supplierProductMappingIds: Collection<UUID>,
    ): List<SupplierProductPriceEntity>

    @Query(
        """
        SELECT price
        FROM SupplierProductPriceEntity price
        WHERE price.tenantId = :tenantId
          AND price.supplierProductMappingId = :mappingId
          AND price.status = 'active'
          AND price.effectiveFrom <= :effectiveOn
          AND (price.effectiveTo IS NULL OR price.effectiveTo >= :effectiveOn)
        ORDER BY price.effectiveFrom DESC
        LIMIT 1
        """,
    )
    fun findEffectivePrice(
        @Param("tenantId") tenantId: UUID,
        @Param("mappingId") mappingId: UUID,
        @Param("effectiveOn") effectiveOn: LocalDate,
    ): SupplierProductPriceEntity?

    @Query(
        """
        SELECT price FROM SupplierProductPriceEntity price
        WHERE price.tenantId = :tenantId
          AND price.supplierProductMappingId IN :mappingIds
          AND price.status = 'active'
          AND price.effectiveFrom <= :effectiveOn
          AND (price.effectiveTo IS NULL OR price.effectiveTo >= :effectiveOn)
        ORDER BY price.effectiveFrom DESC
        """,
    )
    fun findAllEffectivePrices(
        @Param("tenantId") tenantId: UUID,
        @Param("mappingIds") mappingIds: Collection<UUID>,
        @Param("effectiveOn") effectiveOn: LocalDate,
    ): List<SupplierProductPriceEntity>

    // The compatibility status formula uses the database date. Tenant-date reads
    // must instead honor the supplied business date, including its boundary.
    @Query(
        """
        SELECT price FROM SupplierProductPriceEntity price
        WHERE price.tenantId = :tenantId
          AND price.supplierProductMappingId IN :mappingIds
          AND price.effectiveFrom <= :effectiveOn
          AND (price.effectiveTo IS NULL OR price.effectiveTo >= :effectiveOn)
        """,
    )
    fun findAllEffectivePricesOnBusinessDate(
        @Param("tenantId") tenantId: UUID,
        @Param("mappingIds") mappingIds: Collection<UUID>,
        @Param("effectiveOn") effectiveOn: LocalDate,
    ): List<SupplierProductPriceEntity>

}
