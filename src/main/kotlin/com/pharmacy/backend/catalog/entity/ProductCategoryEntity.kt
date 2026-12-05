package com.pharmacy.backend.catalog.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Immutable
import org.hibernate.annotations.Subselect
import org.hibernate.annotations.Synchronize

@Entity
@Immutable
@Synchronize("product", "product_family")
@Subselect(
    """
    SELECT CAST(md5(category_source.tenant_id::text || ':' || category_source.name) AS uuid) AS product_category_id,
           category_source.tenant_id,
           category_source.name,
           TRUE AS active,
           MIN(category_source.created_at) AS created_at,
           MAX(category_source.updated_at) AS updated_at,
           0::bigint AS entity_version
    FROM (
        SELECT tenant_id, category AS name, created_at, updated_at FROM product
        UNION ALL
        SELECT tenant_id, category AS name, created_at, updated_at FROM product_family
    ) category_source
    GROUP BY category_source.tenant_id, category_source.name
    """,
)
class ProductCategoryEntity(
    @Id
    @Column(name = "product_category_id", nullable = false)
    val id: UUID,
    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,
    @Column(nullable = false)
    val name: String,
    @Column(nullable = false)
    val active: Boolean,
    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
    @Column(name = "updated_at", nullable = false)
    val updatedAt: Instant,
    @Column(name = "entity_version", nullable = false)
    val entityVersion: Long,
)
