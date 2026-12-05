package com.pharmacy.backend.purchase.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "purchase_transaction_detail")
class PurchaseTransactionDetailEntity(
    @Id
    @Column(name = "purchase_transaction_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "purchase_transaction_id", nullable = false)
    val purchaseTransactionId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "supplier_product_id", nullable = false)
    val supplierProductMappingId: UUID,

    @Column(name = "chargeable_product_pack_unit_id", nullable = false)
    val packUnitId: UUID?,

    @Column(name = "chargeable_entered_quantity", nullable = false)
    val packCount: Int?,

    @Column(name = "chargeable_base_units_per_unit_snapshot", nullable = false)
    val conversionQuantitySnapshot: Int,

    @Column(name = "chargeable_base_quantity", nullable = false)
    val purchasedBaseQuantity: Int,

    @Column(name = "bonus_base_quantity", nullable = false)
    val bonusBaseQuantity: Int,

    @Column(name = "bonus_product_pack_unit_id")
    val bonusPackUnitId: UUID?,

    @Column(name = "bonus_entered_quantity", nullable = false)
    val bonusPackCount: Int,

    @Column(name = "bonus_base_units_per_unit_snapshot")
    val bonusConversionQuantitySnapshot: Int?,

    @Column(name = "received_base_quantity", nullable = false)
    val totalReceivedBaseQuantity: Int,

    @Column(name = "purchase_base_unit_price_snapshot", nullable = false)
    val purchaseBaseUnitPriceSnapshot: BigDecimal,

    @Column(name = "purchase_amount", nullable = false)
    val purchaseAmount: BigDecimal,

    @Column(name = "effective_inventory_unit_cost")
    val effectiveUnitCost: BigDecimal?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "purchase_request_detail_id")
    val purchaseRequestDetailId: UUID? = null,

    @Column(name = "allocated_invoice_adjustment_amount", nullable = false)
    val allocatedInvoiceAdjustmentAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "inventory_cost_amount", nullable = false)
    val inventoryCostAmount: BigDecimal = purchaseAmount,

    @Column(name = "dispatch_product_price_id")
    val dispatchProductPriceId: UUID? = null,

    @Column(name = "dispatch_unit_price_snapshot")
    val dispatchUnitPriceSnapshot: BigDecimal? = null,

    @Column(name = "internal_supply_amount")
    val internalSupplyAmount: BigDecimal? = null,

    @Column(name = "effective_internal_supply_unit_cost")
    val effectiveInternalSupplyUnitCost: BigDecimal? = null,

    @Column(name = "car_receipt_company_margin_amount")
    val carReceiptCompanyMarginAmount: BigDecimal? = null,

    @Column(name = "line_action", nullable = false)
    val lineAction: String = "purchase",

    @Column(name = "inventory_base_quantity_delta", nullable = false)
    val inventoryBaseQuantityDelta: Int = totalReceivedBaseQuantity,

    @Column(name = "signed_purchase_amount", nullable = false)
    val signedPurchaseAmount: BigDecimal = purchaseAmount,

    @Column(name = "return_reason_code")
    val returnReasonCode: String? = null,

    @Column(name = "return_memo")
    val returnMemo: String? = null,

    @Column(name = "chargeable_unit_code_snapshot", nullable = false)
    val chargeableUnitCodeSnapshot: String = "EA",

    @Column(name = "bonus_unit_code_snapshot")
    val bonusUnitCodeSnapshot: String? = null,

    @Column(name = "supplier_product_price_id")
    val supplierProductPriceId: UUID? = null,

    @Column(name = "promotion_memo")
    val promotionMemo: String? = null,

    @Column(name = "courier_request_detail_id")
    val courierRequestDetailId: UUID? = null,

    @Column(name = "inventory_movement_id")
    var inventoryMovementId: UUID? = null,

    @Column(name = "memo")
    val memo: String? = null,
)
