package com.pharmacy.backend.visit.mapper

import com.pharmacy.backend.visit.dto.VisitHistoryItemDto
import com.pharmacy.backend.visit.dto.VisitHistoryLineDto
import com.pharmacy.backend.visit.entity.VisitSessionDetailEntity
import com.pharmacy.backend.visit.entity.VisitSessionHeaderEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface VisitHistoryEntityMapper {
    @Mapping(target = "visitSessionId", source = "id")
    @Mapping(target = "accountName", constant = "")
    @Mapping(
        target = "finalizedAt",
        expression = "java(java.util.Objects.requireNonNull(entity.getFinalizedAt()))",
    )
    @Mapping(
        target = "netSalesAmount",
        expression = "java(entity.getSaleAmount().subtract(entity.getReturnAmount()))",
    )
    @Mapping(target = "itemCount", ignore = true)
    @Mapping(target = "lines", expression = "java(java.util.Collections.emptyList())")
    @Mapping(target = "financialState", ignore = true)
    fun toHistoryItemDto(entity: VisitSessionHeaderEntity): VisitHistoryItemDto

    @Mapping(target = "productName", constant = "")
    @Mapping(target = "variantName", constant = "")
    @Mapping(target = "quantity", source = "saleQuantity")
    @Mapping(
        target = "unitPrice",
        expression = "java(entity.getSaleUnitPrice() == null ? java.math.BigDecimal.ZERO : entity.getSaleUnitPrice())",
    )
    @Mapping(
        target = "amount",
        expression = "java((entity.getSaleUnitPrice() == null ? java.math.BigDecimal.ZERO : entity.getSaleUnitPrice()).multiply(java.math.BigDecimal.valueOf(entity.getSaleQuantity())))",
    )
    fun toHistoryLineDto(entity: VisitSessionDetailEntity): VisitHistoryLineDto
}
