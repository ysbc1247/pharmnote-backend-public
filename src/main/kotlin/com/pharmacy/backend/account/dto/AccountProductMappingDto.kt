package com.pharmacy.backend.account.dto

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class AccountProductMappingDto(
    val id: UUID,
    val accountId: UUID,
    val productId: UUID,
    val preferred: Boolean,
    val priceFloor: BigDecimal?,
    val accountDefaultPrice: BigDecimal?,
    val note: String?,
    val status: String,
    val updatedAt: Instant,
    val accountSalePriceEffectiveFrom: LocalDate?,
    val displayOrder: Int,
    val versionToken: Long,
)
