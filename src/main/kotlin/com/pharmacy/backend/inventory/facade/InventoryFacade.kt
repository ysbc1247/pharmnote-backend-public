package com.pharmacy.backend.inventory.facade

import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.inventory.dto.InventoryAdjustmentCommandDto
import com.pharmacy.backend.inventory.dto.InventoryMovementDto
import com.pharmacy.backend.inventory.dto.StockBalanceDto
import com.pharmacy.backend.inventory.dto.StockLocationDto
import com.pharmacy.backend.inventory.service.InventoryService
import java.util.UUID
import org.springframework.stereotype.Component

@Component
class InventoryFacade(
    private val inventoryService: InventoryService,
) {
    fun listLocations(
        actor: ActorDto,
        query: PageQueryDto,
    ): PageResultDto<StockLocationDto> =
        inventoryService.listLocations(actor, query)

    fun getCentralCourierSource(actor: ActorDto): StockLocationDto =
        inventoryService.getCentralCourierSource(actor)

    fun listBalances(
        actor: ActorDto,
        locationId: UUID?,
        query: PageQueryDto,
    ): PageResultDto<StockBalanceDto> =
        inventoryService.listBalances(actor, locationId, query)

    fun listMovements(
        actor: ActorDto,
        locationId: UUID?,
        query: PageQueryDto,
    ): PageResultDto<InventoryMovementDto> =
        inventoryService.listMovements(actor, locationId, query)

    fun adjust(command: InventoryAdjustmentCommandDto): InventoryMovementDto =
        inventoryService.adjust(command)
}
