package com.pharmacy.backend.purchaserequest.dto

import com.pharmacy.backend.common.security.ActorDto
import java.math.BigDecimal
import java.util.UUID

data class PurchaseRequestLineCommandDto(
    val supplierProductId: UUID,
    val productVariantId: UUID,
    val chargeablePackUnitId: UUID,
    val chargeableQuantity: Int,
    val bonusPackUnitId: UUID?,
    val bonusQuantity: Int,
    val promotionMemo: String?,
    val lineAction: String = "purchase",
    val purchaseBaseUnitPrice: BigDecimal? = null,
    val returnReasonCode: String? = null,
    val returnMemo: String? = null,
)

data class CreatePurchaseRequestDraftCommandDto(
    val actor: ActorDto,
    val supplierId: UUID,
    val lines: List<PurchaseRequestLineCommandDto>,
    val idempotencyKey: String,
)

data class SavePurchaseRequestDraftCommandDto(
    val actor: ActorDto,
    val requestId: UUID,
    val versionToken: Long,
    val lines: List<PurchaseRequestLineCommandDto>,
    val idempotencyKey: String,
)

data class PurchaseRequestActionCommandDto(
    val actor: ActorDto,
    val requestId: UUID,
    val versionToken: Long,
    val idempotencyKey: String,
)

data class ReturnPurchaseRequestCommandDto(
    val actor: ActorDto,
    val requestId: UUID,
    val versionToken: Long,
    val reasonCode: String,
    val memo: String?,
    val idempotencyKey: String,
    val lineRemarks: List<PurchaseRequestLineRemarkCommandDto> = emptyList(),
)

data class PurchaseRequestLineRemarkCommandDto(val requestDetailId: UUID, val remark: String)

data class AdjustPurchaseRequestPriceCommandDto(
    val actor: ActorDto,
    val requestId: UUID,
    val requestDetailId: UUID,
    val versionToken: Long,
    val adjustedPurchaseBaseUnitPrice: BigDecimal,
    val reasonCode: String?,
    val idempotencyKey: String,
)

data class PrintPurchaseStatementCommandDto(
    val actor: ActorDto,
    val requestId: UUID,
    val outputFormat: String,
    val printReason: String?,
    val idempotencyKey: String,
)
