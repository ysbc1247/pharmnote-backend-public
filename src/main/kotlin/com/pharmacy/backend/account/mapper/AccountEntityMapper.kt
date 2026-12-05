package com.pharmacy.backend.account.mapper

import com.pharmacy.backend.account.dto.AccountDto
import com.pharmacy.backend.account.dto.AccountProductMappingDto
import com.pharmacy.backend.account.entity.AccountEntity
import com.pharmacy.backend.account.entity.AccountProductMappingEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface AccountEntityMapper {
    @Mapping(target = "createdByUserName", ignore = true)
    @Mapping(
        target = "productMappings",
        expression = "java(java.util.Collections.emptyList())",
    )
    fun toDto(entity: AccountEntity): AccountDto

    @Mapping(target = "versionToken", expression = "java(entity.getUpdatedAt().toEpochMilli())")
    fun toDto(entity: AccountProductMappingEntity): AccountProductMappingDto
}
