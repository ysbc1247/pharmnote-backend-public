package com.pharmacy.backend.catalog.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "product_family")
class ProductFamilyEntity(
    @Id
    @Column(name = "product_family_id", nullable = false)
    val id: UUID,
    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,
    @Column(name = "family_code")
    var familyCode: String?,
    @Column(name = "family_name", nullable = false)
    var name: String,
    @Formula("CAST(md5(CAST(tenant_id AS varchar) || ':' || category) AS uuid)")
    var categoryId: UUID?,
    @Column(name = "category")
    var category: String?,
    @Column(name = "display_order", nullable = false)
    var displayOrder: Int,
    @Column
    var memo: String?,
    @Column(nullable = false)
    var active: Boolean,
    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,
    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,
    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,
)
