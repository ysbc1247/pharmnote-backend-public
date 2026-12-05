package com.pharmacy.backend.supply.mapper

import com.pharmacy.backend.supply.dto.InternalSupplyDetailDto
import com.pharmacy.backend.supply.dto.InternalSupplyDto
import com.pharmacy.backend.supply.entity.InternalSupplyDetailEntity
import com.pharmacy.backend.supply.entity.InternalSupplyHeaderEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface InternalSupplyEntityMapper {
    @Mapping(
        target = "details",
        expression = "java(java.util.Collections.emptyList())",
    )
    fun toDto(entity: InternalSupplyHeaderEntity): InternalSupplyDto

    @Mapping(target = "productId", ignore = true)
    @Mapping(target = "productCode", ignore = true)
    @Mapping(target = "productName", ignore = true)
    @Mapping(target = "productNameAbbr", ignore = true)
    @Mapping(target = "variantName", ignore = true)
    @Mapping(target = "specification", ignore = true)
    @Mapping(target = "unitCode", ignore = true)
    fun toDto(entity: InternalSupplyDetailEntity): InternalSupplyDetailDto
}
