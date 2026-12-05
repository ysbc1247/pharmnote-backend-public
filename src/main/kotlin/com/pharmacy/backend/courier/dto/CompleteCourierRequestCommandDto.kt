package com.pharmacy.backend.courier.dto

import java.math.BigDecimal
import com.pharmacy.backend.common.security.ActorDto
import java.util.UUID

data class CompleteCourierRequestCommandDto(
    val actor: ActorDto,
    val courierRequestId: UUID,
    val lines: List<CompleteCourierRequestLineCommandDto>,
    val supplierStatementNumber: String?,
    val note: String?,
    val idempotencyKey: String,
    val shippingFee: BigDecimal? = null,
)
