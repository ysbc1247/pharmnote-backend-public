package com.pharmacy.backend.courier.dto

import java.time.Instant
import java.util.UUID

data class CourierStatementDto(
    val courierRequestId: UUID,
    val courierShipmentId: UUID,
    val supplierStatementNumber: String?,
    val completedAt: Instant,
    val recipientName: String,
    val phone: String,
    val addressLine1: String,
    val addressLine2: String?,
    val postalCode: String?,
    val lines: List<CourierStatementLineDto>,
)
