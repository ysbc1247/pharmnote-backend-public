package com.pharmacy.backend.catalog.mapper

import com.pharmacy.backend.catalog.dto.PackUnitDto
import com.pharmacy.backend.catalog.dto.ProductDto
import com.pharmacy.backend.catalog.dto.ProductPriceDto
import com.pharmacy.backend.catalog.dto.ProductVariantDto
import com.pharmacy.backend.catalog.entity.PackUnitEntity
import com.pharmacy.backend.catalog.entity.ProductEntity
import com.pharmacy.backend.catalog.entity.ProductPriceEntity
import com.pharmacy.backend.catalog.entity.ProductVariantEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface CatalogEntityMapper {
    @Mapping(
        target = "variants",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "versionToken", expression = "java(entity.getUpdatedAt().toEpochMilli())")
    @Mapping(target = "categoryName", ignore = true)
    @Mapping(target = "activationReady", constant = "false")
    @Mapping(target = "hasCurrentDefaultSalePrice", constant = "false")
    @Mapping(target = "defaultSalePrice", expression = "java(entity.getDefaultSalePrice() == null ? java.math.BigDecimal.ZERO : entity.getDefaultSalePrice())")
    @Mapping(target = "createdByUserId", ignore = true)
    @Mapping(target = "updatedByUserId", ignore = true)
    @Mapping(target = "createdByUserName", ignore = true)
    @Mapping(target = "updatedByUserName", ignore = true)
    fun toDto(entity: ProductEntity): ProductDto

    @Mapping(
        target = "packUnits",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "versionToken", expression = "java(entity.getUpdatedAt().toEpochMilli())")
    fun toDto(entity: ProductVariantEntity): ProductVariantDto

    @Mapping(target = "versionToken", expression = "java(entity.getUpdatedAt().toEpochMilli())")
    fun toDto(entity: PackUnitEntity): PackUnitDto

    @Mapping(target = "unitPrice", source = "defaultAccountSalePrice")
    @Mapping(target = "priceType", constant = "default_sale")
    fun toDto(entity: ProductPriceEntity): ProductPriceDto
}
