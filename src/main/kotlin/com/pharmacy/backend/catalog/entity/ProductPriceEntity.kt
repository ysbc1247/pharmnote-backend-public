package com.pharmacy.backend.catalog.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "product_price")
class ProductPriceEntity(
    @Id
    @Column(name = "product_price_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "product_id", nullable = false)
    val productId: UUID,

    @Column(name = "dispatch_unit_price", nullable = false)
    var dispatchUnitPrice: BigDecimal,

    @Column(name = "default_account_sale_price", nullable = false)
    var defaultAccountSalePrice: BigDecimal,

    @Column(name = "recommended_retail_price")
    var recommendedRetailPrice: BigDecimal?,

    @Column(name = "effective_from", nullable = false)
    var effectiveFrom: LocalDate,

    @Column(name = "effective_to")
    var effectiveTo: LocalDate?,

    @Formula("(CASE WHEN effective_to IS NULL OR effective_to >= CURRENT_DATE THEN 'active' ELSE 'inactive' END)")
    var status: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "created_by_user_id", nullable = false)
    val createdBy: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,

    @Column(name = "change_reason")
    var changeReason: String?,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Transient
    var unitPrice: BigDecimal = defaultAccountSalePrice,

    @Transient
    var priceType: String = "default_sale",
)
