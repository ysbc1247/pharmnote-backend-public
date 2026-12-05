package com.pharmacy.backend.inventory.dto

import java.util.UUID

data class StockLocationDto(
    val id: UUID,
    val code: String,
    val name: String,
    val locationType: String,
    val ownerUserId: UUID?,
    val status: String,
)
