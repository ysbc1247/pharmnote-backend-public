package com.pharmacy.backend.visit.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import jakarta.persistence.Transient
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.Formula

@Entity
@Table(name = "visit_session_detail")
class VisitSessionDetailEntity(
    @Id
    @Column(name = "visit_session_detail_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "visit_session_id", nullable = false)
    val visitSessionId: UUID,

    @Column(name = "product_variant_id", nullable = false)
    val productVariantId: UUID,

    @Column(name = "line_action", nullable = false)
    val lineType: String,

    @Column(name = "required_quantity", nullable = false)
    var requestedQuantity: Int,

    @Transient
    var vehicleAvailableSnapshot: Int,

    @Formula("confirmed_quantity")
    var securedQuantity: Int = 0,

    @Column(name = "confirmed_quantity", nullable = false)
    var saleQuantity: Int,

    @Column(name = "order_request_quantity", nullable = false)
    var backorderQuantity: Int,

    @Column(name = "recommended_unit_price")
    var recommendedUnitPrice: BigDecimal?,

    @Column(name = "actual_unit_price", nullable = false)
    var saleUnitPrice: BigDecimal?,

    @Column(name = "price_override_reason")
    var priceChangeReason: String?,

    @Column(name = "memo")
    var note: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,

    @Formula("CAST(FLOOR(date_part('epoch', updated_at) * 1000) AS bigint)")
    var entityVersion: Long,

    @Column(name = "signed_line_amount", nullable = false)
    var signedLineAmount: BigDecimal = when (lineType) {
        "return" -> (saleUnitPrice ?: BigDecimal.ZERO).multiply(saleQuantity.toBigDecimal()).negate()
        "sample" -> BigDecimal.ZERO
        else -> (saleUnitPrice ?: BigDecimal.ZERO).multiply(saleQuantity.toBigDecimal())
    },

    @Column(name = "item_status", nullable = false)
    var itemStatus: String = "identified",

    @Column(name = "original_sales_transaction_detail_id")
    var originalSalesTransactionDetailId: UUID? = null,

    @Column(name = "return_reason_code")
    var returnReasonCode: String? = null,

    @Column(name = "unlinked_return_reason")
    var unlinkedReturnReason: String? = null,
    @Column(name = "recommended_price_source_type")
    var recommendedPriceSourceType: String? = null,

    @Column(name = "recommended_price_source_id")
    var recommendedPriceSourceId: UUID? = null,

    @Column(name = "recommended_price_reference_date")
    var recommendedPriceReferenceDate: LocalDate? = null,

    @Column(name = "price_overridden_by_user_id")
    var priceOverriddenByUserId: UUID? = null,

    @Column(name = "price_overridden_at")
    var priceOverriddenAt: Instant? = null,
    @Column(name = "source_order_request_id")
    var sourceOrderRequestId: UUID? = null,
) {
    @PrePersist
    @PreUpdate
    fun synchronizeCanonicalAmounts() {
        if (recommendedUnitPrice == null) recommendedUnitPrice = BigDecimal.ZERO
        if (saleUnitPrice == null || lineType == "sample") saleUnitPrice = BigDecimal.ZERO
        signedLineAmount = when (lineType) {
            "return" -> if (originalSalesTransactionDetailId != null) signedLineAmount else saleUnitPrice!!.multiply(saleQuantity.toBigDecimal()).negate()
            "sample" -> BigDecimal.ZERO
            else -> saleUnitPrice!!.multiply(saleQuantity.toBigDecimal())
        }
        signedLineAmount = signedLineAmount.setScale(0, RoundingMode.HALF_UP)
        itemStatus = when {
            saleQuantity > 0 && backorderQuantity > 0 -> "order_requested"
            backorderQuantity > 0 -> "order_requested"
            saleQuantity > 0 -> "available_confirmed"
            else -> "identified"
        }
    }
}
