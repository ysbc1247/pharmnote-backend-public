package com.pharmacy.backend.transaction.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.transaction.dto.TransactionLedgerQuery
import com.pharmacy.backend.transaction.service.TransactionLedgerService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class TransactionLedgerFacade(
    private val service: TransactionLedgerService,
    private val export: com.pharmacy.backend.transaction.service.TransactionLedgerExportService,
) {
    fun list(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean) = service.list(actor, query, purchase)
    fun detail(actor: ActorDto, kind: String, id: UUID) = service.detail(actor, kind, id)
    fun options(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean) = service.options(actor, query, purchase)
    fun export(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean, output: java.io.OutputStream): String =
        export.write(actor, query, purchase, output)
}
