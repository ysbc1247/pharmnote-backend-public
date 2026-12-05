package com.pharmacy.backend.account.entity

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
@Table(name = "account_product_mapping")
class AccountProductMappingEntity(
    @Id
    @Column(name = "account_product_mapping_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "account_id", nullable = false)
    val accountId: UUID,

    @Column(name = "product_id", nullable = false)
    val productId: UUID,

    @Formula("(display_order = 0)")
    var preferred: Boolean,

    @Transient
    var priceFloor: BigDecimal?,

    @Column(name = "account_sale_unit_price")
    var accountDefaultPrice: BigDecimal?,

    @Transient
    var note: String?,

    @Formula("(CASE WHEN active THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "account_sale_price_effective_from")
    var accountSalePriceEffectiveFrom: java.time.LocalDate?,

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
)
