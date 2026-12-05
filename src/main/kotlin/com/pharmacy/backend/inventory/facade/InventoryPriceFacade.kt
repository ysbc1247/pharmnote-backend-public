package com.pharmacy.backend.inventory.facade

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.inventory.dto.InventoryPriceHistoryQuery
import com.pharmacy.backend.inventory.service.InventoryPriceService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class InventoryPriceFacade(private val service: InventoryPriceService) {
    fun summaries(actor: ActorDto, variants: List<UUID>) = service.summaries(actor, variants)
    fun history(actor: ActorDto, variant: UUID, kind: String, query: InventoryPriceHistoryQuery) = service.history(actor, variant, kind, query)
}
