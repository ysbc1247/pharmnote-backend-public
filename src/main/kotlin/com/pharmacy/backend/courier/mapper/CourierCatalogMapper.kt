package com.pharmacy.backend.courier.mapper

import com.pharmacy.backend.courier.dto.CourierCatalogProductDto
import com.pharmacy.backend.supplier.entity.SupplierProductMappingEntity
import com.pharmacy.backend.supplier.entity.SupplierProductPriceEntity
import java.time.LocalDate
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface CourierCatalogMapper {
    @Mapping(target = "supplierId", source = "mapping.supplierId")
    @Mapping(target = "supplierProductMappingId", source = "mapping.id")
    @Mapping(target = "productId", source = "mapping.productId")
    @Mapping(target = "currentPurchaseBaseUnitPrice", source = "price.purchaseBaseUnitPrice")
    @Mapping(target = "priceEffectiveFrom", source = "price.effectiveFrom")
    fun toDto(mapping: SupplierProductMappingEntity, price: SupplierProductPriceEntity?, businessDate: LocalDate): CourierCatalogProductDto
}
