package com.pharmacy.backend.courier.controller.response

import com.pharmacy.backend.courier.dto.CourierStatementDto
import java.time.Instant
import java.util.UUID

data class CourierStatementResponse(
    val courierRequestId: UUID,
    val courierShipmentId: UUID,
    val supplierStatementNumber: String?,
    val completedAt: Instant,
    val recipientName: String,
    val phone: String,
    val addressLine1: String,
    val addressLine2: String?,
    val postalCode: String?,
    val lines: List<CourierStatementLineResponse>,
) {
    companion object {
        fun from(dto: CourierStatementDto) = CourierStatementResponse(
            courierRequestId = dto.courierRequestId,
            courierShipmentId = dto.courierShipmentId,
            supplierStatementNumber = dto.supplierStatementNumber,
            completedAt = dto.completedAt,
            recipientName = dto.recipientName,
            phone = dto.phone,
            addressLine1 = dto.addressLine1,
            addressLine2 = dto.addressLine2,
            postalCode = dto.postalCode,
            lines = dto.lines.map {
                CourierStatementLineResponse(
                    productVariantId = it.productVariantId,
                    shippedQuantity = it.shippedQuantity,
                    saleUnitPrice = it.saleUnitPrice,
                )
            },
        )
    }
}
