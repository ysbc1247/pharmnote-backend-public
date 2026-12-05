package com.pharmacy.backend.account.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class UpsertAccountProductCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val productId: UUID,
    val preferred: Boolean,
    val priceFloor: BigDecimal?,
    val accountDefaultPrice: BigDecimal?,
    val note: String?,
    val status: String,
    val accountSalePriceEffectiveFrom: LocalDate? = null,
    val displayOrder: Int? = null,
    val changeReason: String? = null,
    val versionToken: Long? = null,
    val createOnly: Boolean = false,
)
