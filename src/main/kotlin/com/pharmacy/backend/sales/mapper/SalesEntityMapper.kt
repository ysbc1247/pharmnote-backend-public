package com.pharmacy.backend.sales.mapper

import com.pharmacy.backend.sales.dto.SalesTransactionDetailDto
import com.pharmacy.backend.sales.dto.SalesTransactionDto
import com.pharmacy.backend.sales.dto.VehicleCourierHistoryDto
import com.pharmacy.backend.sales.dto.VehicleCourierHistoryLineDto
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import com.pharmacy.backend.sales.entity.SalesTransactionHeaderEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface SalesEntityMapper {
    @Mapping(
        target = "details",
        expression = "java(java.util.Collections.emptyList())",
    )
    fun toDto(entity: SalesTransactionHeaderEntity): SalesTransactionDto

    @Mapping(target = "remainingReturnQuantity", ignore = true)
    fun toDto(entity: SalesTransactionDetailEntity): SalesTransactionDetailDto

    @Mapping(target = "transactionNo", source = "salesTransactionNo")
    @Mapping(target = "totalSalesAmount", source = "totalAmount")
    @Mapping(target = "accountName", ignore = true)
    @Mapping(target = "lines", expression = "java(java.util.Collections.emptyList())")
    fun toVehicleCourierHistoryDto(entity: SalesTransactionHeaderEntity): VehicleCourierHistoryDto

    @Mapping(target = "unitPrice", source = "unitPriceSnapshot")
    @Mapping(target = "productName", ignore = true)
    @Mapping(target = "variantName", ignore = true)
    fun toVehicleCourierHistoryLineDto(entity: SalesTransactionDetailEntity): VehicleCourierHistoryLineDto
}
