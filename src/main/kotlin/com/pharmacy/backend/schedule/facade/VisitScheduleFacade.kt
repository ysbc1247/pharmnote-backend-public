package com.pharmacy.backend.schedule.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.schedule.dto.CompleteVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.CancelVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.CreateVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.UpdateVisitScheduleCommandDto
import com.pharmacy.backend.schedule.dto.VisitScheduleDto
import com.pharmacy.backend.schedule.dto.VisitScheduleFilterDto
import com.pharmacy.backend.schedule.service.VisitScheduleService
import java.time.LocalDate
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class VisitScheduleFacade(
    private val visitScheduleService: VisitScheduleService,
) {
    fun list(
        actor: ActorDto,
        filter: VisitScheduleFilterDto,
        query: PageQueryDto,
    ): PageResultDto<VisitScheduleDto> =
        visitScheduleService.list(actor, filter, query)

    fun create(command: CreateVisitScheduleCommandDto): VisitScheduleDto =
        visitScheduleService.create(command)

    fun createBulk(commands: List<CreateVisitScheduleCommandDto>): List<VisitScheduleDto> =
        visitScheduleService.createBulk(commands)

    fun get(actor: ActorDto, scheduleId: UUID): VisitScheduleDto =
        visitScheduleService.get(actor, scheduleId)

    fun update(command: UpdateVisitScheduleCommandDto): VisitScheduleDto =
        visitScheduleService.update(command)

    fun complete(command: CompleteVisitScheduleCommandDto): VisitScheduleDto =
        visitScheduleService.complete(command)

    fun cancel(command: CancelVisitScheduleCommandDto): VisitScheduleDto =
        visitScheduleService.cancel(command)

    fun today(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<VisitScheduleDto> = visitScheduleService.today(actor, query)

    fun listAccountHistory(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<VisitScheduleDto> =
        visitScheduleService.listAccountHistory(actor, accountId, query)
}
