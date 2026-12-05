package com.pharmacy.backend.catalog.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "product_variant")
class ProductVariantEntity(
    @Id
    @Column(name = "product_variant_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "product_id", nullable = false)
    val productId: UUID,

    @Column(name = "variant_code")
    var sku: String?,

    @Column(name = "variant_name", nullable = false)
    var displayName: String,

    @Column(name = "specification_text")
    var specificationText: String?,

    @Transient
    var barcode: String?,

    @Formula("(SELECT product.base_unit_code FROM product product WHERE product.product_id = product_id AND product.tenant_id = tenant_id)")
    var baseUnit: String,

    @Column(name = "sales_increment_quantity", nullable = false)
    var salesIncrementQuantity: Int,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "size_option")
    var sizeOption: String?,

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

    @Formula("variant_code")
    var variantCode: String?,

    @Formula("variant_name")
    var variantName: String?,
)
