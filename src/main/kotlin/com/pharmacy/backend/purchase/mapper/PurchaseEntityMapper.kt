package com.pharmacy.backend.purchase.mapper

import com.pharmacy.backend.purchase.dto.PurchaseTransactionDetailDto
import com.pharmacy.backend.purchase.dto.PurchaseTransactionDto
import com.pharmacy.backend.purchase.entity.PurchaseTransactionDetailEntity
import com.pharmacy.backend.purchase.entity.PurchaseTransactionHeaderEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface PurchaseEntityMapper {
    @Mapping(
        target = "details",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "reversalTransactionId", ignore = true)
    @Mapping(target = "reversalReason", ignore = true)
    @Mapping(target = "reversedAt", ignore = true)
    @Mapping(target = "reversedByUserId", ignore = true)
    fun toDto(entity: PurchaseTransactionHeaderEntity): PurchaseTransactionDto

    fun toDto(entity: PurchaseTransactionDetailEntity): PurchaseTransactionDetailDto
}
