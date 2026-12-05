package com.pharmacy.backend.purchaserequest.dto

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class PurchaseRequestHistoryItemDto(
    val id: UUID,
    val eventCode: String,
    val summary: String,
    val occurredAt: Instant,
    val actorUserId: UUID?,
    val actorName: String?,
    val contextAvailable: Boolean,
    val revisionNo: Int?,
    val fromStatus: String?,
    val toStatus: String?,
    val reasonCode: String?,
    val memo: String?,
    val lineRemarks: List<PurchaseRequestLineRemarkSnapshotDto>?,
)

data class PurchaseRequestHistoryPageDto(
    val items: List<PurchaseRequestHistoryItemDto>,
    val nextCursor: String?,
    val from: LocalDate,
    val to: LocalDate,
)

internal fun purchaseLifecycleContext(revisionNo: Int, fromStatus: String?, toStatus: String,
    reasonCode: String? = null, memo: String? = null): Map<String, String> = buildMap {
    put("lifecycle.schemaVersion", "1")
    put("lifecycle.revisionNo", revisionNo.toString())
    put("lifecycle.toStatus", toStatus)
    fromStatus?.let { put("lifecycle.fromStatus", it) }
    reasonCode?.let { put("lifecycle.reasonCode", it) }
    memo?.let { put("lifecycle.memo", it) }
}

data class PurchaseRequestLineRemarkSnapshotDto(
    val requestDetailId: UUID,
    val productId: UUID,
    val productVariantId: UUID,
    val productNameSnapshot: String,
    val productVariantNameSnapshot: String,
    val lineAction: String,
    val remark: String,
)
