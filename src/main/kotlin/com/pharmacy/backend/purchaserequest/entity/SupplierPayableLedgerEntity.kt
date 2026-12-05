package com.pharmacy.backend.purchaserequest.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "supplier_payable_ledger")
class SupplierPayableLedgerEntity(
    @Id
    @Column(name = "supplier_payable_ledger_id", nullable = false)
    val id: UUID,

    @Column(name = "tenant_id", nullable = false)
    val tenantId: UUID,

    @Column(name = "supplier_payable_account_id", nullable = false)
    val supplierPayableAccountId: UUID,

    @Column(name = "ledger_sequence_no", nullable = false)
    val ledgerSequenceNo: Long,

    @Column(name = "effective_business_date", nullable = false)
    val effectiveBusinessDate: LocalDate,

    @Column(name = "entry_type", nullable = false)
    val entryType: String,

    @Column(name = "amount_delta", nullable = false)
    val amountDelta: BigDecimal,

    @Column(name = "balance_after", nullable = false)
    val balanceAfter: BigDecimal,

    @Column(name = "source_purchase_transaction_id")
    val sourcePurchaseTransactionId: UUID?,

    @Column(name = "source_supplier_payment_id")
    val sourceSupplierPaymentId: UUID?,

    @Column(name = "reversal_of_supplier_payable_ledger_id")
    val reversalOfSupplierPayableLedgerId: UUID?,

    @Column(name = "idempotency_key", nullable = false)
    val idempotencyKey: String,

    @Column(name = "created_by_user_id", nullable = false)
    val createdByUserId: UUID,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "remark")
    val remark: String? = null,

    @Column(name = "settlement_ledger_type", nullable = false)
    val settlementLedgerType: String = "external_supplier_payable",

    @Column(name = "source_internal_supply_id")
    val sourceInternalSupplyId: UUID? = null,
    @Column(name = "goods_settlement_amount")
    val goodsSettlementAmount: BigDecimal? = null,

    @Column(name = "shipping_fee")
    val shippingFee: BigDecimal? = null,
)
