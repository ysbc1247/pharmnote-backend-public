package com.pharmacy.backend.receivable.mapper

import com.pharmacy.backend.receivable.dto.ReceivableLedgerDto
import com.pharmacy.backend.receivable.entity.ReceivableLedgerEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface ReceivableEntityMapper {
    fun toDto(entity: ReceivableLedgerEntity): ReceivableLedgerDto
}
