package com.pharmacy.backend.visit.facade

import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.visit.dto.AutosaveVisitLineCommandDto
import com.pharmacy.backend.visit.dto.ConfirmVisitClientCommandDto
import com.pharmacy.backend.visit.dto.FinalizeVisitSessionCommandDto
import com.pharmacy.backend.visit.dto.FinalizeVisitSessionDto
import com.pharmacy.backend.visit.dto.SaveVisitPickingLineCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPreparationLineCommandDto
import com.pharmacy.backend.visit.dto.SaveVisitPreparationSnapshotCommandDto
import com.pharmacy.backend.visit.dto.StartVisitSessionCommandDto
import com.pharmacy.backend.visit.dto.VisitHistoryItemDto
import com.pharmacy.backend.visit.dto.VisitHistoryQueryDto
import com.pharmacy.backend.visit.dto.VisitSessionDto
import com.pharmacy.backend.visit.dto.VisitShareMessageDto
import com.pharmacy.backend.visit.dto.VisitSettlementDto
import com.pharmacy.backend.visit.service.VisitSessionService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class VisitSessionFacade(
    private val visitSessionService: VisitSessionService,
) {
    fun start(command: StartVisitSessionCommandDto): VisitSessionDto =
        visitSessionService.start(command)

    fun get(actor: ActorDto, sessionId: UUID): VisitSessionDto =
        visitSessionService.get(actor, sessionId)

    fun inProgress(actor: ActorDto): List<VisitSessionDto> =
        visitSessionService.inProgress(actor)

    fun abandon(actor: ActorDto, sessionId: UUID): VisitSessionDto =
        visitSessionService.abandon(actor, sessionId)

    fun history(query: VisitHistoryQueryDto): PageResultDto<VisitHistoryItemDto> =
        visitSessionService.history(query)

    fun confirmVehicleInventory(actor: ActorDto, sessionId: UUID): VisitSessionDto =
        visitSessionService.confirmVehicleInventory(actor, sessionId)

    fun confirmClient(command: ConfirmVisitClientCommandDto): VisitSessionDto =
        visitSessionService.confirmClient(command)

    fun clientSignature(actor: ActorDto, sessionId: UUID): ByteArray =
        visitSessionService.clientSignature(actor, sessionId)

    fun completeRestock(actor: ActorDto, sessionId: UUID): VisitSessionDto =
        visitSessionService.completeRestock(actor, sessionId)

    fun settlement(actor: ActorDto, sessionId: UUID): VisitSettlementDto =
        visitSessionService.settlement(actor, sessionId)

    fun shareMessage(actor: ActorDto, sessionId: UUID): VisitShareMessageDto =
        visitSessionService.shareMessage(actor, sessionId)

    fun autosaveLine(command: AutosaveVisitLineCommandDto): VisitSessionDto =
        visitSessionService.autosaveLine(command)

    fun savePreparationLine(command: SaveVisitPreparationLineCommandDto): VisitSessionDto =
        visitSessionService.savePreparationLine(command)

    fun savePreparationSnapshot(command: SaveVisitPreparationSnapshotCommandDto): VisitSessionDto =
        visitSessionService.savePreparationSnapshot(command)

    fun savePickingLine(command: SaveVisitPickingLineCommandDto): VisitSessionDto =
        visitSessionService.savePickingLine(command)

    fun finalize(command: FinalizeVisitSessionCommandDto): FinalizeVisitSessionDto =
        visitSessionService.finalize(command)
}
