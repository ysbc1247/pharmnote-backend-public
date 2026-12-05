package com.pharmacy.backend.catalog.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "product_pack_unit")
class PackUnitEntity(
    @Id
    @Column(name = "product_pack_unit_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "unit_name", nullable = false)
    var name: String,

    @Column(name = "base_quantity", nullable = false)
    var conversionQuantity: Int,

    @Column(name = "is_default_purchase_unit", nullable = false)
    var defaultPurchase: Boolean,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "purchase_enabled", nullable = false)
    var purchaseEnabled: Boolean,

    @Column(name = "display_order", nullable = false)
    var displayOrder: Int,

    @Column(name = "active", nullable = false)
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

    @Column(name = "unit_code")
    var unitCode: String,
)
