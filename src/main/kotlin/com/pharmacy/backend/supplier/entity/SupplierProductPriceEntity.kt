package com.pharmacy.backend.supplier.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "supplier_product_price")
class SupplierProductPriceEntity(
    @Id
    @Column(name = "supplier_product_price_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_product_id", nullable = false)
    val supplierProductMappingId: UUID,

    @Column(name = "purchase_base_unit_price", nullable = false)
    var purchaseBaseUnitPrice: BigDecimal,

    @Column(name = "effective_from", nullable = false)
    var effectiveFrom: LocalDate,

    @Column(name = "effective_to")
    var effectiveTo: LocalDate?,

    @org.hibernate.annotations.Formula("(CASE WHEN effective_to IS NULL OR effective_to >= CURRENT_DATE THEN 'active' ELSE 'inactive' END)")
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
)
