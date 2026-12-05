package com.pharmacy.backend.courier.mapper

import com.pharmacy.backend.courier.dto.CourierRequestDetailDto
import com.pharmacy.backend.courier.dto.CourierRequestDto
import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity
import com.pharmacy.backend.courier.entity.CourierRequestHeaderEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface CourierEntityMapper {
    @Mapping(
        target = "details",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "requestNo", source = "courierRequestNo")
    @Mapping(target = "shippingFeeConfirmedByUserName", ignore = true)
    @Mapping(target = "accountName", ignore = true)
    @Mapping(target = "salesRepName", ignore = true)
    @Mapping(target = "supplierName", ignore = true)
    @Mapping(target = "priceProvenanceRefreshRequired", ignore = true)
    fun toDto(entity: CourierRequestHeaderEntity): CourierRequestDto

    @Mapping(target = "productCode", ignore = true)
    @Mapping(target = "productName", ignore = true)
    @Mapping(target = "variantName", ignore = true)
    @Mapping(target = "supplierProductCode", ignore = true)
    @Mapping(target = "requestedPurchaseUnitPrice", ignore = true)
    @Mapping(target = "currentPurchaseUnitPrice", ignore = true)
    @Mapping(target = "purchasePriceAdjustmentReason", ignore = true)
    @Mapping(target = "purchasePriceAdjustedAt", ignore = true)
    @Mapping(target = "priceProvenanceRefreshRequired", ignore = true)
    fun toDto(entity: CourierRequestDetailEntity): CourierRequestDetailDto
}
