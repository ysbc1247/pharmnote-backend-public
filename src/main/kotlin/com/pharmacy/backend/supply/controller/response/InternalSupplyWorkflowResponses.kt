package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.CentralSupplyConfigDto
import com.pharmacy.backend.supply.dto.InternalReceivableAccountDto
import com.pharmacy.backend.supply.dto.InternalReceivableLedgerDto
import com.pharmacy.backend.supply.dto.InternalSupplyCatalogItemDto
import com.pharmacy.backend.supply.dto.InternalSupplyPackUnitDto
import com.pharmacy.backend.supply.dto.InternalSupplyStatementDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class CentralSupplyConfigResponse(
    val releaseMode: String,
    val policyVersion: Long,
    val changedAt: Instant?,
    val changeReason: String?,
) {
    companion object {
        fun from(dto: CentralSupplyConfigDto) = CentralSupplyConfigResponse(
            dto.releaseMode,
            dto.policyVersion,
            dto.changedAt,
            dto.changeReason,
        )
    }
}

data class InternalSupplyCatalogItemResponse(
    val productId: UUID,
    val productVariantId: UUID,
    val productCode: String?,
    val productName: String,
    val productNameAbbr: String?,
    val variantName: String,
    val specification: String?,
    val unitCode: String,
    val centralStockQuantity: Int,
    val suggestedDispatchUnitPrice: BigDecimal?,
    val packUnits: List<InternalSupplyPackUnitResponse>,
) {
    companion object {
        fun from(dto: InternalSupplyCatalogItemDto) = InternalSupplyCatalogItemResponse(
            dto.productId,
            dto.productVariantId,
            dto.productCode,
            dto.productName,
            dto.productNameAbbr,
            dto.variantName,
            dto.specification,
            dto.unitCode,
            dto.centralStockQuantity,
            dto.suggestedDispatchUnitPrice,
            dto.packUnits.map(InternalSupplyPackUnitResponse::from),
        )
    }
}

data class InternalSupplyPackUnitResponse(
    val id: UUID,
    val name: String,
    val unitCode: String,
    val conversionQuantity: Int,
) {
    companion object {
        fun from(dto: InternalSupplyPackUnitDto) = InternalSupplyPackUnitResponse(
            dto.id,
            dto.name,
            dto.unitCode,
            dto.conversionQuantity,
        )
    }
}

data class InternalReceivableAccountResponse(
    val id: UUID,
    val responsibleUserId: UUID,
    val responsibleUserName: String,
    val currentReceivableAmount: BigDecimal,
    val version: Long,
    val updatedAt: Instant,
) {
    companion object {
        fun from(dto: InternalReceivableAccountDto) = InternalReceivableAccountResponse(
            dto.id,
            dto.responsibleUserId,
            dto.responsibleUserName,
            dto.currentReceivableAmount,
            dto.version,
            dto.updatedAt,
        )
    }
}

data class InternalReceivableLedgerResponse(
    val id: UUID,
    val accountId: UUID,
    val entryType: String,
    val amountDelta: BigDecimal,
    val balanceAfter: BigDecimal,
    val sourceInternalSupplyId: UUID?,
    val occurredAt: Instant,
    val remark: String?,
    val goodsSettlementAmount: BigDecimal? = null,
    val shippingFee: BigDecimal? = null,
) {
    companion object {
        fun from(dto: InternalReceivableLedgerDto) = InternalReceivableLedgerResponse(
            dto.id,
            dto.accountId,
            dto.entryType,
            dto.amountDelta,
            dto.balanceAfter,
            dto.sourceInternalSupplyId,
            dto.occurredAt,
            dto.remark,
            dto.goodsSettlementAmount,
            dto.shippingFee,
        )
    }
}

data class InternalSupplyStatementResponse(
    val id: UUID,
    val statementNo: String,
    val status: String,
    val statementDate: LocalDate,
    val sellerName: String,
    val sellerRegistrationNoSnapshot: String?,
    val buyerName: String,
    val buyerRegistrationNoSnapshot: String?,
    val responsibleUserName: String,
    val totalAmount: BigDecimal,
    val supplyAmount: BigDecimal,
    val vatAmount: BigDecimal,
    val previousReceivableBalance: BigDecimal?,
    val currentReceivableBalance: BigDecimal?,
    val reversalOfStatementId: UUID?,
    val lines: List<InternalSupplyStatementLineResponse>,
) {
    companion object {
        fun from(dto: InternalSupplyStatementDto) = InternalSupplyStatementResponse(
            dto.id,
            dto.statementNo,
            dto.status,
            dto.statementDate,
            dto.sellerName,
            dto.sellerRegistrationNoSnapshot,
            dto.buyerName,
            dto.buyerRegistrationNoSnapshot,
            dto.responsibleUserName,
            dto.totalAmount,
            dto.supplyAmount,
            dto.vatAmount,
            dto.previousReceivableBalance,
            dto.currentReceivableBalance,
            dto.reversalOfStatementId,
            dto.lines.map {
                InternalSupplyStatementLineResponse(
                    it.lineNo,
                    it.productCode,
                    it.productName,
                    it.variantName,
                    it.unitCode,
                    it.quantity,
                    it.unitPrice,
                    it.amount,
                    it.enteredQuantitySnapshot,
                    it.packUnitNameSnapshot,
                    it.packUnitCodeSnapshot,
                    it.baseUnitsPerPackSnapshot,
                    it.packUnitPriceSnapshot,
                    it.packInputDescriptionSnapshot,
                )
            },
        )
    }
}

data class InternalSupplyStatementLineResponse(
    val lineNo: Int,
    val productCode: String?,
    val productName: String,
    val variantName: String?,
    val unitCode: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val amount: BigDecimal,
    val enteredQuantitySnapshot: Int?,
    val packUnitNameSnapshot: String?,
    val packUnitCodeSnapshot: String?,
    val baseUnitsPerPackSnapshot: Int?,
    val packUnitPriceSnapshot: BigDecimal?,
    val packInputDescriptionSnapshot: String?,
)
