package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "purchase_request_detail")
class PurchaseRequestDetailEntity(
    @Id
    @Column(name = "purchase_request_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "purchase_request_header_id", nullable = false)
    val purchaseRequestHeaderId: UUID,

    @Column(name = "line_no", nullable = false)
    val lineNo: Int,

    @Column(name = "display_order", nullable = false)
    val displayOrder: Int,

    @Column(name = "supplier_product_id", nullable = false)
    val supplierProductId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "chargeable_product_pack_unit_id", nullable = false)
    val chargeableProductPackUnitId: UUID,

    @Column(name = "chargeable_unit_code_snapshot", nullable = false)
    val chargeableUnitCodeSnapshot: String,

    @Column(name = "chargeable_base_units_per_unit_snapshot", nullable = false)
    val chargeableBaseUnitsPerUnitSnapshot: Int,

    @Column(name = "chargeable_entered_quantity", nullable = false)
    val chargeableEnteredQuantity: Int,

    @Column(name = "chargeable_base_quantity", nullable = false)
    val chargeableBaseQuantity: Int,

    @Column(name = "bonus_product_pack_unit_id")
    val bonusProductPackUnitId: UUID?,

    @Column(name = "bonus_unit_code_snapshot")
    val bonusUnitCodeSnapshot: String?,

    @Column(name = "bonus_base_units_per_unit_snapshot")
    val bonusBaseUnitsPerUnitSnapshot: Int?,

    @Column(name = "bonus_entered_quantity", nullable = false)
    val bonusEnteredQuantity: Int,

    @Column(name = "bonus_base_quantity", nullable = false)
    val bonusBaseQuantity: Int,

    @Column(name = "received_base_quantity", nullable = false)
    val receivedBaseQuantity: Int,

    @Column(name = "supplier_product_price_id")
    val requestedSupplierProductPriceId: UUID?,

    @Column(name = "purchase_base_unit_price_snapshot", nullable = false)
    val requestedPurchaseBaseUnitPriceSnapshot: BigDecimal,

    @Column(name = "requested_purchase_amount", nullable = false)
    val requestedPurchaseAmount: BigDecimal,

    @Column(name = "supplier_final_base_unit_price_snapshot", nullable = false)
    var confirmedPurchaseBaseUnitPriceSnapshot: BigDecimal,

    @Column(name = "supplier_final_purchase_amount", nullable = false)
    var confirmedPurchaseAmount: BigDecimal,

    @Column(name = "promotion_memo")
    val promotionMemo: String?,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "updated_by_user_id", nullable = false)
    var updatedByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Version
    @Column(name = "row_version", nullable = false)
    var entityVersion: Long,

    @Column(name = "line_action", nullable = false)
    val lineAction: String = "purchase",

    @Column(name = "signed_final_purchase_amount", nullable = false)
    var signedFinalPurchaseAmount: BigDecimal = confirmedPurchaseAmount,

    @Column(name = "supplier_price_changed_by_user_id")
    var supplierPriceChangedByUserId: UUID? = null,

    @Column(name = "supplier_price_changed_at")
    var supplierPriceChangedAt: Instant? = null,

    @Column(name = "return_reason_code")
    val lineReturnReasonCode: String? = null,

    @Column(name = "return_memo")
    val lineReturnMemo: String? = null,
)
