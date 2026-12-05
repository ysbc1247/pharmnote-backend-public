package com.pharmacy.backend.visit.mapper

import com.pharmacy.backend.visit.dto.VisitSessionDetailDto
import com.pharmacy.backend.visit.dto.VisitSessionDto
import com.pharmacy.backend.visit.entity.VisitSessionDetailEntity
import com.pharmacy.backend.visit.entity.VisitSessionHeaderEntity
import org.mapstruct.Mapper
import org.mapstruct.Mapping

@Mapper(componentModel = "spring")
interface VisitSessionEntityMapper {
    @Mapping(
        target = "details",
        expression = "java(java.util.Collections.emptyList())",
    )
    @Mapping(target = "sampleAmount", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "version", source = "entityVersion")
    fun toDto(entity: VisitSessionHeaderEntity): VisitSessionDto

    @Mapping(
        target = "lineType",
        expression = "java(entity.getLineType().equals(\"restock\") ? \"sale\" : entity.getLineType())",
    )
    fun toDto(entity: VisitSessionDetailEntity): VisitSessionDetailDto
}
