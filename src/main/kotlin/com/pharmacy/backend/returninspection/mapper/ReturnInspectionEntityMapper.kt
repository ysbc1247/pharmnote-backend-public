package com.pharmacy.backend.returninspection.mapper

import com.pharmacy.backend.returninspection.dto.ReturnInspectionDto
import com.pharmacy.backend.returninspection.entity.ReturnInspectionEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface ReturnInspectionEntityMapper {
    fun toDto(entity: ReturnInspectionEntity): ReturnInspectionDto
}
