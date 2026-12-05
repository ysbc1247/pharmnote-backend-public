package com.pharmacy.backend.visit.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class SaveVisitPreparationSnapshotCommandDto(
    val actor: ActorDto,
    val sessionId: UUID,
    val expectedVersion: Long,
    val lines: List<VisitPreparationSnapshotLineCommandDto>,
    val confirmPreparation: Boolean,
)

data class VisitPreparationSnapshotLineCommandDto(
    val productVariantId: UUID,
    val lineType: String,
    val requestedQuantity: Int,
    val saleUnitPrice: BigDecimal,
    val priceChangeReason: String?,
    val note: String?,
    val originalSalesTransactionDetailId: UUID? = null,
    val returnReasonCode: String? = null,
    val unlinkedReturnReason: String? = null,
    val sourceOrderRequestId: UUID? = null,
)
