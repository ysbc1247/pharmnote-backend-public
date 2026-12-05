package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.entity.ProductFamilyEntity
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.jpa.repository.Lock
import jakarta.persistence.LockModeType

interface ProductFamilyRepository : JpaRepository<ProductFamilyEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): ProductFamilyEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT family FROM ProductFamilyEntity family WHERE family.tenantId = :tenantId AND family.id = :id")
    fun findForUpdate(@Param("tenantId") tenantId: UUID, @Param("id") id: UUID): ProductFamilyEntity?

    fun findAllByTenantIdAndIdIn(
        tenantId: UUID,
        ids: Collection<UUID>,
    ): List<ProductFamilyEntity>

    @Query(
        """
        SELECT DISTINCT family
        FROM ProductFamilyEntity family
        LEFT JOIN ProductEntity product
          ON product.tenantId = family.tenantId AND product.productFamilyId = family.id
        LEFT JOIN ProductVariantEntity variant
          ON variant.tenantId = family.tenantId AND variant.productId = product.id
        WHERE family.tenantId = :tenantId
          AND (:active IS NULL OR family.active = :active)
          AND (
            :query = ''
            OR LOWER(family.name) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(COALESCE(family.familyCode, '')) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(product.name) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(COALESCE(product.productNameAbbr, '')) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(COALESCE(product.code, '')) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(variant.displayName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(variant.sku) LIKE LOWER(CONCAT('%', :query, '%'))
          )
        """,
    )
    fun search(
        @Param("tenantId") tenantId: UUID,
        @Param("query") query: String,
        @Param("active") active: Boolean?,
        pageable: Pageable,
    ): Page<ProductFamilyEntity>
}
