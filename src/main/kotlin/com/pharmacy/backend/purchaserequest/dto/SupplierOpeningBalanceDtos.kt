package com.pharmacy.backend.purchaserequest.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class SupplierPayableResponsibleUserDto(
    val id: UUID,
    val name: String,
    val openingBalanceRegistered: Boolean,
    val openingBalanceAccountId: UUID?,
    val openingBalanceAmount: BigDecimal?,
    val openingBalanceEffectiveBusinessDate: LocalDate?,
    val openingBalanceRemark: String?,
)

data class CreateSupplierOpeningBalanceCommandDto(
    val actor: ActorDto,
    val responsibleUserId: UUID,
    val effectiveBusinessDate: LocalDate,
    val amount: BigDecimal,
    val remark: String,
    val idempotencyKey: String,
)
