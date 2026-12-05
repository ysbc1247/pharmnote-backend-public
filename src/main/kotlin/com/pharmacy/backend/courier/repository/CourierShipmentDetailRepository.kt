package com.pharmacy.backend.courier.repository

import com.pharmacy.backend.courier.entity.CourierShipmentDetailEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface CourierShipmentDetailRepository :
    JpaRepository<CourierShipmentDetailEntity, UUID> {
    fun findAllByTenantIdAndCourierShipmentIdOrderByCreatedAt(
        tenantId: UUID,
        courierShipmentId: UUID,
    ): List<CourierShipmentDetailEntity>
}
