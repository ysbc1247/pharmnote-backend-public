package com.pharmacy.backend.sales.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CreateSalesTransactionCommandDto(
    val actor: ActorDto,
    val accountId: UUID,
    val visitSessionId: UUID?,
    val transactionType: String,
    val lines: List<SalesLineCommandDto>,
    val discountAmount: BigDecimal,
    val signatureStorageKey: String?,
    val signatureSha256: String?,
    val transactionAt: Instant,
    val note: String?,
    val idempotencyKey: String,
    val salesChannel: String? = null,
    val deliveryMemo: String? = null,
)
