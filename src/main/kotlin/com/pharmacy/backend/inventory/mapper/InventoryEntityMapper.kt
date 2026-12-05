package com.pharmacy.backend.inventory.mapper

import com.pharmacy.backend.inventory.dto.InventoryMovementDto
import com.pharmacy.backend.inventory.dto.StockBalanceDto
import com.pharmacy.backend.inventory.dto.StockLocationDto
import com.pharmacy.backend.inventory.entity.InventoryMovementEntity
import com.pharmacy.backend.inventory.entity.StockBalanceEntity
import com.pharmacy.backend.inventory.entity.StockLocationEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface InventoryEntityMapper {
    @Mapping(target = "stockLocationName", ignore = true)
    @Mapping(target = "stockLocationType", ignore = true)
    @Mapping(target = "productVariantName", ignore = true)
    @Mapping(target = "productVariantSku", ignore = true)
    fun toDto(entity: StockBalanceEntity): StockBalanceDto

    @Mapping(target = "stockLocationName", ignore = true)
    @Mapping(target = "stockLocationType", ignore = true)
    @Mapping(target = "productVariantName", ignore = true)
    @Mapping(target = "productVariantSku", ignore = true)
    fun toDto(entity: InventoryMovementEntity): InventoryMovementDto

    fun toDto(entity: StockLocationEntity): StockLocationDto
}
