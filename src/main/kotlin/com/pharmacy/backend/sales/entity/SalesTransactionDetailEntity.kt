package com.pharmacy.backend.sales.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "sales_transaction_detail")
class SalesTransactionDetailEntity(
    @Id
    @Column(name = "sales_transaction_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "sales_transaction_id", nullable = false)
    val salesTransactionId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "line_action", nullable = false)
    val lineType: String,

    @Column(nullable = false)
    val quantity: Int,

    @Column(name = "actual_account_sale_price", nullable = false)
    val unitPriceSnapshot: BigDecimal,

    @Column(name = "signed_line_amount", nullable = false)
    val amount: BigDecimal,

    @Column(name = "company_cost_unit_snapshot", nullable = false)
    val unitCostSnapshot: BigDecimal,

    @Column(name = "dispatch_unit_price_snapshot", nullable = false)
    val dispatchUnitPriceSnapshot: BigDecimal,

    @Column(name = "company_cost_amount", nullable = false)
    val costAmount: BigDecimal,

    @Formula("(SELECT header.created_at FROM sales_transaction_header header WHERE header.sales_transaction_id = sales_transaction_id)")
    val createdAt: Instant,

    @Column(name = "source_visit_session_detail_id")
    val sourceVisitSessionDetailId: UUID? = null,

    @Column(name = "source_courier_shipment_detail_id")
    val sourceCourierShipmentDetailId: UUID? = null,

    @Column(name = "inventory_out_movement_id")
    var inventoryOutMovementId: UUID? = null,

    @Column(name = "purchase_unit_price_snapshot", nullable = false)
    val purchaseUnitPriceSnapshot: BigDecimal = unitCostSnapshot,

    @Column(name = "default_sale_price_snapshot", nullable = false)
    val defaultSalePriceSnapshot: BigDecimal = unitPriceSnapshot,

    @Column(name = "recommended_retail_price_snapshot")
    val recommendedRetailPriceSnapshot: BigDecimal? = null,

    @Column(name = "recommended_sale_unit_price_snapshot", nullable = false)
    val recommendedSaleUnitPriceSnapshot: BigDecimal = unitPriceSnapshot,

    @Column(name = "price_source_type", nullable = false)
    val priceSourceType: String = "manual",

    @Column(name = "price_source_id")
    val priceSourceId: UUID? = null,

    @Column(name = "price_reference_date", nullable = false)
    val priceReferenceDate: LocalDate = createdAt.atZone(java.time.ZoneOffset.UTC).toLocalDate(),

    @Column(name = "price_override_reason")
    val priceOverrideReason: String? = null,

    @Column(name = "price_overridden_by_user_id")
    val priceOverriddenByUserId: UUID? = null,

    @Column(name = "price_overridden_at")
    val priceOverriddenAt: Instant? = null,

    @Column(name = "internal_supply_cost_unit_snapshot", nullable = false)
    val internalSupplyCostUnitSnapshot: BigDecimal = dispatchUnitPriceSnapshot,

    @Column(name = "internal_supply_amount", nullable = false)
    val internalSupplyAmount: BigDecimal = dispatchUnitPriceSnapshot.multiply(quantity.toBigDecimal()),

    @Column(name = "company_margin_amount", nullable = false)
    val companyMarginAmount: BigDecimal = internalSupplyAmount.subtract(costAmount),

    @Column(name = "rep_margin_amount", nullable = false)
    val repMarginAmount: BigDecimal = amount.subtract(internalSupplyAmount),

    @Column(name = "total_margin_amount", nullable = false)
    val totalMarginAmount: BigDecimal = amount.subtract(costAmount),

    @Column(name = "original_sales_transaction_detail_id")
    val originalSalesTransactionDetailId: UUID? = null,

    @Column(name = "return_reason_code")
    val returnReasonCode: String? = null,

    @Column(name = "unlinked_return_reason")
    val unlinkedReturnReason: String? = null,

    @Column(name = "memo")
    val memo: String? = null,
)
