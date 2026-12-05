package com.pharmacy.backend.schedule.mapper

import com.pharmacy.backend.schedule.dto.VisitScheduleDto
import com.pharmacy.backend.schedule.entity.VisitScheduleEntity
import org.mapstruct.Mapper

@Mapper(componentModel = "spring")
interface VisitScheduleEntityMapper {
    fun toDto(entity: VisitScheduleEntity): VisitScheduleDto
}
