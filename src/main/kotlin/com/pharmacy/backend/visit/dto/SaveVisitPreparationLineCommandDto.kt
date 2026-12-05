package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class SaveVisitPreparationLineCommandDto(
    val actor: ActorDto,
    val sessionId: UUID,
    val productVariantId: UUID,
    val lineType: String,
    val requestedQuantity: Int,
    val recommendedUnitPrice: BigDecimal?,
    val saleUnitPrice: BigDecimal?,
    val note: String?,
    val originalSalesTransactionDetailId: UUID? = null,
    val returnReasonCode: String? = null,
    val unlinkedReturnReason: String? = null,
    val priceChangeReason: String? = null,
    val sourceOrderRequestId: UUID? = null,
)
