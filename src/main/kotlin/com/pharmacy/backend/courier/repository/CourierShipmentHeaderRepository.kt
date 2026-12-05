package com.pharmacy.backend.courier.repository

import com.pharmacy.backend.courier.entity.CourierShipmentHeaderEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface CourierShipmentHeaderRepository :
    JpaRepository<CourierShipmentHeaderEntity, UUID> {
    fun findByTenantIdAndIdempotencyKey(
        tenantId: UUID,
        idempotencyKey: String,
    ): CourierShipmentHeaderEntity?

    fun findByTenantIdAndCourierRequestId(
        tenantId: UUID,
        courierRequestId: UUID,
    ): CourierShipmentHeaderEntity?

    fun findByTenantIdAndId(
        tenantId: UUID,
        id: UUID,
    ): CourierShipmentHeaderEntity?
}
