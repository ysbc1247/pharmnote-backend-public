package com.pharmacy.backend.accounttransfer.mapper

import com.pharmacy.backend.accounttransfer.dto.AccountTransferDto
import com.pharmacy.backend.accounttransfer.entity.AccountTransferEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface AccountTransferEntityMapper {
    fun toDto(entity: AccountTransferEntity): AccountTransferDto
}
