package com.pharmacy.backend.returninspection.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.returninspection.dto.DisposeReturnCommandDto
import com.pharmacy.backend.returninspection.dto.ReturnInspectionDto
import com.pharmacy.backend.returninspection.service.ReturnInspectionService
import org.springframework.stereotype.Component

@Component
class ReturnInspectionFacade(
    private val returnInspectionService: ReturnInspectionService,
) {
    fun list(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<ReturnInspectionDto> =
        returnInspectionService.list(actor, query)

    fun dispose(command: DisposeReturnCommandDto): ReturnInspectionDto =
        returnInspectionService.dispose(command)
}
