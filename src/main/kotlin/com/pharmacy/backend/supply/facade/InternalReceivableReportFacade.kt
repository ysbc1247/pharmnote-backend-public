package com.pharmacy.backend.supply.facade

import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.supply.dto.InternalReceivableEntryPage
import com.pharmacy.backend.supply.dto.InternalReceivableOwnerRow
import com.pharmacy.backend.supply.dto.InternalReceivableQuery
import com.pharmacy.backend.supply.dto.InternalReceivableReport
import com.pharmacy.backend.supply.service.InternalReceivableReportService
import java.io.OutputStream
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class InternalReceivableReportFacade(private val service: InternalReceivableReportService) {
    fun report(actor: ActorDto, query: InternalReceivableQuery): InternalReceivableReport =
        service.report(actor, query)

    fun ledger(actor: ActorDto, accountId: UUID, query: InternalReceivableQuery): InternalReceivableEntryPage =
        service.ledger(actor, accountId, query)

    fun options(actor: ActorDto, search: String, page: Int, size: Int): PageResultDto<InternalReceivableOwnerRow> =
        service.options(actor, search, page, size)

    fun export(actor: ActorDto, query: InternalReceivableQuery, scope: String, accountId: UUID?, output: OutputStream) =
        service.export(actor, query, scope, accountId, output)
}
