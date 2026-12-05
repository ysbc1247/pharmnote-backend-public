package com.pharmacy.backend.order.mapper

import com.pharmacy.backend.order.dto.OrderRequestDto
import com.pharmacy.backend.order.entity.OrderRequestEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface OrderRequestEntityMapper {
    fun toDto(entity: OrderRequestEntity): OrderRequestDto
}
