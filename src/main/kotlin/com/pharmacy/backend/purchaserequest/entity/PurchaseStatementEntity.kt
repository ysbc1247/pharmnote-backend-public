package com.pharmacy.backend.purchaserequest.entity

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
@Table(name = "trade_statement")
class PurchaseStatementEntity(
    @Id
    @Column(name = "trade_statement_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "statement_no", nullable = false)
    val statementNo: String,

    @Column(name = "version_no", nullable = false)
    val versionNo: Int,

    @Column(name = "statement_status", nullable = false)
    val statementStatus: String,

    @Formula("(SELECT request.purchase_request_header_id FROM purchase_request_header request WHERE request.posted_purchase_transaction_id = source_purchase_transaction_id LIMIT 1)")
    val purchaseRequestHeaderId: UUID?,

    @Formula("COALESCE((SELECT request.revision_no FROM purchase_request_header request WHERE request.posted_purchase_transaction_id = source_purchase_transaction_id LIMIT 1), 0)")
    val requestRevisionNoSnapshot: Int,

    @Column(name = "source_purchase_transaction_id")
    val purchaseTransactionId: UUID?,

    @Column(name = "seller_supplier_id")
    val supplierId: UUID?,

    @Column(name = "seller_legal_name_snapshot", nullable = false)
    val supplierNameSnapshot: String,

    @Column(name = "seller_registration_no_snapshot")
    val supplierRegistrationNoSnapshot: String?,

    @Column(name = "seller_business_type_snapshot")
    val supplierBusinessTypeSnapshot: String?,

    @Column(name = "seller_business_item_snapshot")
    val supplierBusinessItemSnapshot: String?,

    @Column(name = "seller_representative_name_snapshot")
    val supplierRepresentativeNameSnapshot: String?,

    @Column(name = "seller_address_snapshot")
    val supplierAddressSnapshot: String?,

    @Column(name = "buyer_tenant_id")
    val buyerTenantId: UUID?,

    @Column(name = "buyer_legal_name_snapshot", nullable = false)
    val buyerLegalNameSnapshot: String,

    @Column(name = "buyer_registration_no_snapshot")
    val buyerRegistrationNoSnapshot: String?,

    @Column(name = "buyer_business_type_snapshot")
    val buyerBusinessTypeSnapshot: String?,

    @Column(name = "buyer_business_item_snapshot")
    val buyerBusinessItemSnapshot: String?,

    @Column(name = "buyer_representative_name_snapshot")
    val buyerRepresentativeNameSnapshot: String?,

    @Column(name = "buyer_address_snapshot")
    val buyerAddressSnapshot: String?,

    @Column(name = "responsible_user_id", nullable = false)
    val responsibleUserId: UUID,

    @Column(name = "responsible_user_name_snapshot", nullable = false)
    val responsibleUserNameSnapshot: String,

    @Column(name = "fulfillment_stock_location_id")
    val deliveryStockLocationId: UUID?,

    @Formula("CASE WHEN source_courier_shipment_id IS NOT NULL THEN CASE WHEN statement_type_code = 'account_sale' THEN NULLIF(delivery_address_snapshot, '') ELSE NULL END ELSE (SELECT location.location_name FROM stock_location location WHERE location.stock_location_id = fulfillment_stock_location_id) END")
    val deliveryLocationNameSnapshot: String?,

    @Column(name = "delivery_recipient_name_snapshot")
    val receiverNameSnapshot: String?,

    @Formula("COALESCE((SELECT p.purchase_date FROM purchase_transaction_header p WHERE p.tenant_id = tenant_id AND p.purchase_transaction_id = source_purchase_transaction_id), (SELECT i.supply_date FROM internal_supply_header i WHERE i.tenant_id = tenant_id AND i.internal_supply_id = source_internal_supply_id), (SELECT s.sales_transaction_date FROM sales_transaction_header s WHERE s.tenant_id = tenant_id AND s.sales_transaction_id = source_sales_transaction_id), (issued_at AT TIME ZONE (SELECT t.timezone FROM tenant t WHERE t.tenant_id = tenant_id))::date)")
    val statementDate: LocalDate,

    @Column(name = "supply_amount", nullable = false)
    val supplyAmount: BigDecimal,

    @Column(name = "vat_amount", nullable = false)
    val vatAmount: BigDecimal,

    @Column(name = "total_amount", nullable = false)
    val totalAmount: BigDecimal,

    @Column(name = "previous_payable_balance_snapshot")
    val previousPayableBalanceSnapshot: BigDecimal?,

    @Column(name = "current_payable_balance_snapshot")
    val currentPayableBalanceSnapshot: BigDecimal?,

    @Column(name = "issued_by_user_id", nullable = false)
    val issuedByUserId: UUID,

    @Column(name = "issued_at", nullable = false)
    val issuedAt: Instant,

    @Column(name = "voided_by_user_id")
    val voidedByUserId: UUID?,

    @Column(name = "voided_at")
    val voidedAt: Instant?,

    @Transient
    val voidReason: String?,

    @Column(name = "statement_type_code", nullable = false)
    val statementTypeCode: String = "external_purchase",

    @Column(name = "source_internal_supply_id")
    val sourceInternalSupplyId: UUID? = null,

    @Column(name = "source_sales_transaction_id")
    val sourceSalesTransactionId: UUID? = null,

    @Column(name = "source_courier_shipment_id")
    val sourceCourierShipmentId: UUID? = null,

    @Column(name = "seller_party_type", nullable = false)
    val sellerPartyType: String = "supplier",

    @Column(name = "seller_tenant_id")
    val sellerTenantId: UUID? = null,

    @Column(name = "seller_sales_rep_user_id")
    val sellerSalesRepUserId: UUID? = null,

    @Column(name = "buyer_party_type", nullable = false)
    val buyerPartyType: String = "tenant",

    @Column(name = "buyer_account_id")
    val buyerAccountId: UUID? = null,

    @Column(name = "buyer_sales_rep_user_id")
    val buyerSalesRepUserId: UUID? = null,

    @Column(name = "fulfillment_supplier_id")
    val fulfillmentSupplierId: UUID? = supplierId,

    @Column(name = "delivery_address_snapshot")
    val deliveryAddressSnapshot: String? = buyerAddressSnapshot,

    @Column(name = "reversal_of_trade_statement_id")
    val reversalOfTradeStatementId: UUID? = null,

    @Column(name = "payload_hash", nullable = false)
    val payloadHash: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = issuedAt,
    @Column(name = "goods_settlement_amount")
    val goodsSettlementAmount: BigDecimal? = null,

    @Column(name = "shipping_fee")
    val shippingFee: BigDecimal? = null,
    @Column(name = "shipping_fee_supply_amount")
    val shippingFeeSupplyAmount: BigDecimal? = null,
    @Column(name = "shipping_fee_vat_amount")
    val shippingFeeVatAmount: BigDecimal? = null,
)
