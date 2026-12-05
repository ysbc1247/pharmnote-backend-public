package com.pharmacy.backend.catalog.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "product")
class ProductEntity(
    @Id
    @Column(name = "product_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "product_code")
    var code: String?,

    @Column(name = "product_name", nullable = false)
    var name: String,

    @Column(name = "product_name_abbr")
    var productNameAbbr: String?,

    @Transient
    var manufacturerName: String?,

    @Formula("CAST(md5(CAST(tenant_id AS varchar) || ':' || category) AS uuid)")
    var categoryId: UUID,

    @Column(name = "category")
    var category: String?,

    @Column(name = "product_family_id")
    var productFamilyId: UUID?,

    @Column(name = "family_display_order")
    var familyDisplayOrder: Int?,

    @Formula("(SELECT price.default_account_sale_price FROM product_price price WHERE price.tenant_id = tenant_id AND price.product_id = product_id AND price.effective_from <= CURRENT_DATE AND (price.effective_to IS NULL OR price.effective_to >= CURRENT_DATE) ORDER BY price.effective_from DESC, price.created_at DESC LIMIT 1)")
    var defaultSalePrice: BigDecimal,

    @Formula("'taxable'")
    var taxType: String,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "base_unit_code", nullable = false)
    var baseUnitCode: String,

    @Column(name = "memo")
    var memo: String?,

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
)
