package com.pharmacy.backend.order.dto

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class OrderOverviewQueryDto(
    val from: LocalDate?, val to: LocalDate?, val accountId: UUID?,
    val status: String, val includePrevious: Boolean, val search: String?,
    val page: Int, val size: Int,
)

data class OrderOverviewDto(
    val orders: List<OrderOverviewLineDto>,
    val pharmacyCount: Long, val unprocessedCount: Long, val previousUnprocessedCount: Long,
    val page: Int, val size: Int, val totalElements: Long, val totalPages: Int,
)

data class OrderOverviewLineDto(
    val id: UUID, val accountId: UUID, val accountName: String,
    val productVariantId: UUID, val productName: String, val variantName: String,
    val requestedQuantity: Int, val fulfilledQuantity: Int, val remainingQuantity: Int,
    val reservedQuantity: Int, val fulfillmentMethod: String, val status: String,
    val requestedAt: Instant, val previousPeriod: Boolean,
    val courierRequestId: UUID?, val courierStatus: String?, val note: String?,
)
