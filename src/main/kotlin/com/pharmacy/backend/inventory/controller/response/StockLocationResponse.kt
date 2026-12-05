package com.pharmacy.backend.inventory.controller.response

import com.pharmacy.backend.inventory.dto.StockLocationDto
import java.util.UUID

data class StockLocationResponse(
    val id: UUID,
    val code: String,
    val name: String,
    val locationType: String,
    val ownerUserId: UUID?,
    val status: String,
) {
    companion object {
        fun from(dto: StockLocationDto): StockLocationResponse =
            StockLocationResponse(
                id = dto.id,
                code = dto.code,
                name = dto.name,
                locationType = dto.locationType,
                ownerUserId = dto.ownerUserId,
                status = dto.status,
            )
    }
}
