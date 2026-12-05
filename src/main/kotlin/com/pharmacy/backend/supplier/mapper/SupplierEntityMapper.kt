package com.pharmacy.backend.supplier.mapper

import com.pharmacy.backend.supplier.dto.SupplierDto
import com.pharmacy.backend.supplier.dto.SupplierProductMappingDto
import com.pharmacy.backend.supplier.dto.SupplierProductPriceDto
import com.pharmacy.backend.supplier.entity.SupplierEntity
import com.pharmacy.backend.supplier.entity.SupplierProductMappingEntity
import com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface SupplierEntityMapper {
    @Mapping(
        target = "productMappings",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "versionToken", expression = "java(entity.getUpdatedAt().toEpochMilli())")
    fun toDto(entity: SupplierEntity): SupplierDto

    @Mapping(
        target = "prices",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "versionToken", expression = "java(entity.getUpdatedAt().toEpochMilli())")
    fun toDto(entity: SupplierProductMappingEntity): SupplierProductMappingDto

    fun toDto(entity: SupplierProductPriceEntity): SupplierProductPriceDto
}
