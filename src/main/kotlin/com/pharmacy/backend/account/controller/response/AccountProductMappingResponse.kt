package com.pharmacy.backend.account.controller.response

import com.pharmacy.backend.account.dto.AccountProductMappingDto
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class AccountProductMappingResponse(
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
) {
    companion object {
        fun from(dto: AccountProductMappingDto): AccountProductMappingResponse =
            AccountProductMappingResponse(
                id = dto.id,
                accountId = dto.accountId,
                productId = dto.productId,
                preferred = dto.preferred,
                priceFloor = dto.priceFloor,
                accountDefaultPrice = dto.accountDefaultPrice,
                note = dto.note,
                status = dto.status,
                updatedAt = dto.updatedAt,
                accountSalePriceEffectiveFrom = dto.accountSalePriceEffectiveFrom,
                displayOrder = dto.displayOrder,
                versionToken = dto.versionToken,
            )
    }
}
