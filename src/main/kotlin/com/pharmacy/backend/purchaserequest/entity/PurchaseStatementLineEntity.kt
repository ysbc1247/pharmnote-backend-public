package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Transient
import java.math.BigDecimal
import java.util.UUID

@Entity
@Table(name = "trade_statement_line")
class PurchaseStatementLineEntity(
    @Id
    @Column(name = "trade_statement_line_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "trade_statement_id", nullable = false)
    val purchaseStatementId: UUID,

    @Column(name = "line_no", nullable = false)
    val lineNo: Int,

    @Column(name = "line_type_code", nullable = false)
    val lineType: String,

    @Transient
    val purchaseRequestDetailId: UUID?,

    @Column(name = "source_purchase_transaction_detail_id")
    val purchaseTransactionDetailId: UUID?,

    @Column(name = "product_code_snapshot")
    val productCodeSnapshot: String?,

    @Column(name = "product_name_snapshot", nullable = false)
    val productNameSnapshot: String,

    @Column(name = "variant_name_snapshot")
    val variantNameSnapshot: String?,

    @Column(name = "entered_quantity_snapshot")
    val enteredQuantitySnapshot: Int?,

    @Column(name = "pack_unit_name_snapshot")
    val packUnitNameSnapshot: String?,

    @Column(name = "pack_unit_code_snapshot")
    val packUnitCodeSnapshot: String?,

    @Column(name = "base_units_per_pack_snapshot")
    val baseUnitsPerPackSnapshot: Int?,

    @Column(name = "quantity", nullable = false)
    val quantityBase: Int,

    @Column(name = "unit_code_snapshot", nullable = false)
    val baseUnitCodeSnapshot: String,

    @Column(name = "unit_price_snapshot", nullable = false)
    val baseUnitPriceSnapshot: BigDecimal,

    @Column(name = "pack_unit_price_snapshot")
    val packUnitPriceSnapshot: BigDecimal?,

    @Column(name = "line_total_amount", nullable = false)
    val lineAmount: BigDecimal,

    @Column(name = "pack_input_description_snapshot")
    val packInputDescriptionSnapshot: String?,

    @Column(name = "line_memo")
    val promotionMemoSnapshot: String?,

    @Column(name = "source_internal_supply_detail_id")
    val sourceInternalSupplyDetailId: UUID? = null,

    @Column(name = "source_sales_transaction_detail_id")
    val sourceSalesTransactionDetailId: UUID? = null,

    @Column(name = "product_id", nullable = false)
    val productId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "product_name_abbr_snapshot")
    val productNameAbbrSnapshot: String? = null,

    @Column(name = "specification_snapshot")
    val specificationSnapshot: String? = variantNameSnapshot,

    @Column(name = "price_basis_code", nullable = false)
    val priceBasisCode: String = "purchase_base_unit_price",

    @Column(name = "line_supply_amount", nullable = false)
    val lineSupplyAmount: BigDecimal = lineAmount,

    @Column(name = "line_vat_amount", nullable = false)
    val lineVatAmount: BigDecimal = BigDecimal.ZERO,
)
