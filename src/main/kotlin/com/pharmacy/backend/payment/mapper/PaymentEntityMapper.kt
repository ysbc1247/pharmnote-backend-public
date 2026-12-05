package com.pharmacy.backend.payment.mapper

import com.pharmacy.backend.payment.dto.PaymentDto
import com.pharmacy.backend.payment.entity.PaymentEntity
import java.math.BigDecimal
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface PaymentEntityMapper {
    @Mapping(target = "balanceAfter", source = "balanceAfter")
    fun toDto(entity: PaymentEntity, balanceAfter: BigDecimal): PaymentDto
}
