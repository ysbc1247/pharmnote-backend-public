package com.pharmacy.backend.order.repository

import com.pharmacy.backend.order.entity.OrderRequestExecutionEntity
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository

interface OrderRequestExecutionRepository : JpaRepository<OrderRequestExecutionEntity, UUID> {
    fun findAllByTenantIdAndOrderRequestId(tenantId: UUID, orderRequestId: UUID): List<OrderRequestExecutionEntity>
    fun findByTenantIdAndCourierRequestDetailId(tenantId: UUID, courierRequestDetailId: UUID): OrderRequestExecutionEntity?
    fun findAllByTenantIdAndSalesTransactionDetailIdIn(tenantId: UUID, ids: Collection<UUID>): List<OrderRequestExecutionEntity>
}
