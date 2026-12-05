package com.pharmacy.backend.catalog.repository

import com.pharmacy.backend.catalog.entity.ProductEntity
import jakarta.persistence.LockModeType
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ProductRepository : JpaRepository<ProductEntity, UUID> {
    fun findByTenantIdAndId(tenantId: UUID, id: UUID): ProductEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT product FROM ProductEntity product WHERE product.tenantId = :tenantId AND product.id = :id")
    fun findForPriceChange(
        @Param("tenantId") tenantId: UUID,
        @Param("id") id: UUID,
    ): ProductEntity?

    fun findAllByTenantId(tenantId: UUID, pageable: Pageable): Page<ProductEntity>

    fun findAllByTenantIdAndIdIn(tenantId: UUID, ids: Collection<UUID>): List<ProductEntity>

    fun findAllByTenantIdAndProductFamilyIdOrderByFamilyDisplayOrderAscNameAsc(
        tenantId: UUID,
        productFamilyId: UUID,
    ): List<ProductEntity>

    fun findAllByTenantIdAndProductFamilyIdInOrderByProductFamilyIdAscFamilyDisplayOrderAscNameAsc(
        tenantId: UUID,
        productFamilyIds: Collection<UUID>,
    ): List<ProductEntity>

    @Query(
        """
        SELECT product
        FROM ProductEntity product
        WHERE product.tenantId = :tenantId
          AND (
            LOWER(product.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(product.productNameAbbr, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(product.code, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun search(
        @Param("tenantId") tenantId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<ProductEntity>

    @Query(
        """
        SELECT DISTINCT product
        FROM ProductEntity product
        LEFT JOIN ProductVariantEntity variant
          ON variant.tenantId = product.tenantId AND variant.productId = product.id
        WHERE product.tenantId = :tenantId
          AND product.status = 'active'
          AND (
            product.productFamilyId IS NULL
            OR NOT EXISTS (
              SELECT family.id FROM ProductFamilyEntity family
              WHERE family.tenantId = product.tenantId
                AND family.id = product.productFamilyId
                AND family.active = true
            )
          )
          AND (
            :search = ''
            OR LOWER(product.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(product.productNameAbbr, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(product.code, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(variant.displayName) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(variant.sku) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        """,
    )
    fun searchIndependentDisplayProducts(
        @Param("tenantId") tenantId: UUID,
        @Param("search") search: String,
        pageable: Pageable,
    ): Page<ProductEntity>
}
