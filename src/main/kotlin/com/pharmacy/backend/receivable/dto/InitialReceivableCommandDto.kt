package com.pharmacy.backend.receivable.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class InitialReceivableCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val amount: BigDecimal,
    val effectiveBusinessDate: LocalDate,
    val memo: String,
    val idempotencyKey: String,
    val expectedReceivableVersion: Long,
)
