package com.pharmacy.backend.purchaserequest.mapper

import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseStatementLineDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableAccountDto
import com.pharmacy.backend.purchaserequest.dto.SupplierPayableLedgerDto
import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestDetailEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseRequestHeaderEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementEntity
import com.pharmacy.backend.purchaserequest.entity.PurchaseStatementLineEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableAccountEntity
import com.pharmacy.backend.purchaserequest.entity.SupplierPayableLedgerEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface PurchaseRequestEntityMapper {
    @Mapping(target = "supplierName", ignore = true)
    @Mapping(target = "requesterName", ignore = true)
    @Mapping(target = "destinationStockLocationName", ignore = true)
    @Mapping(
        target = "totalReceivedBaseQuantity",
        expression = "java(entity.getRequestedTotalBaseQuantity() + entity.getBonusTotalBaseQuantity())",
    )
    @Mapping(
        target = "netVehicleStockChangeBaseQuantity",
        expression = "java(entity.getRequestedTotalBaseQuantity() + entity.getBonusTotalBaseQuantity() - entity.getRequestedReturnBaseQuantity())",
    )
    @Mapping(target = "versionToken", source = "entityVersion")
    @Mapping(target = "lines", expression = "java(java.util.Collections.emptyList())")
    @Mapping(target = "priceAdjustments", expression = "java(java.util.Collections.emptyList())")
    @Mapping(target = "linePage", constant = "0")
    @Mapping(target = "lineSize", constant = "0")
    @Mapping(target = "lineTotalElements", constant = "0L")
    @Mapping(target = "lineTotalPages", constant = "0")
    fun toDto(entity: PurchaseRequestHeaderEntity): PurchaseRequestDto

    @Mapping(target = "productId", ignore = true)
    @Mapping(target = "productCode", ignore = true)
    @Mapping(target = "productName", ignore = true)
    @Mapping(target = "productFamilyId", ignore = true)
    @Mapping(target = "productFamilyName", ignore = true)
    @Mapping(target = "productVariantName", ignore = true)
    @Mapping(target = "productVariantSpecification", ignore = true)
    @Mapping(target = "chargeablePackUnitName", ignore = true)
    @Mapping(target = "bonusPackUnitName", ignore = true)
    @Mapping(target = "versionToken", source = "entityVersion")
    @Mapping(
        target = "bonusInclusiveAverageUnitCost",
        expression = "java(entity.getReceivedBaseQuantity() == 0 ? java.math.BigDecimal.ZERO : entity.getConfirmedPurchaseAmount().divide(java.math.BigDecimal.valueOf(entity.getReceivedBaseQuantity()), 4, java.math.RoundingMode.HALF_UP))",
    )
    fun toDto(entity: PurchaseRequestDetailEntity): PurchaseRequestLineDto

    @Mapping(target = "lines", expression = "java(java.util.Collections.emptyList())")
    fun toDto(entity: PurchaseStatementEntity): PurchaseStatementDto

    fun toDto(entity: PurchaseStatementLineEntity): PurchaseStatementLineDto

    @Mapping(target = "supplierName", ignore = true)
    @Mapping(target = "responsibleUserName", ignore = true)
    @Mapping(target = "currentPayableAmount", source = "currentPayableAmountCache")
    @Mapping(target = "openingBalanceAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "totalGrossPurchaseAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "totalReturnAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "totalPaymentAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "currentReceivableAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "availableAdvanceAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "latestTransactionAt", ignore = true)
    @Mapping(target = "latestPaymentAt", ignore = true)
    @Mapping(target = "versionToken", source = "payableVersion")
    fun toDto(entity: SupplierPayableAccountEntity): SupplierPayableAccountDto

    @Mapping(target = "appliedAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "remainingAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "settlementStatus", constant = "not_applicable")
    @Mapping(target = "sourcePurchaseTransactionNo", ignore = true)
    @Mapping(target = "sourcePurchaseChannel", ignore = true)
    @Mapping(target = "grossPurchaseAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "returnAmount", expression = "java(java.math.BigDecimal.ZERO)")
    fun toDto(entity: SupplierPayableLedgerEntity): SupplierPayableLedgerDto
}
