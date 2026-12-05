package com.pharmacy.backend.purchase.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class DirectPurchaseLineCommandDto(
    val supplierProductId: UUID,
    val productVariantId: UUID,
    val packUnitId: UUID,
    val quantity: Int,
    val purchaseBaseUnitPrice: BigDecimal?,
    val lineAction: String = "purchase",
    val returnReasonCode: String? = null,
    val returnMemo: String? = null,
)

data class CompleteDirectPurchaseCommandDto(
    val actor: ActorDto,
    val supplierId: UUID,
    val lines: List<DirectPurchaseLineCommandDto>,
    val idempotencyKey: String,
)
