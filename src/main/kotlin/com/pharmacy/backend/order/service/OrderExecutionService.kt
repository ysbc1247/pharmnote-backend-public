package com.pharmacy.backend.order.service

import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.persistence.JpaInsertRepository
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.courier.entity.CourierRequestDetailEntity
import com.pharmacy.backend.order.entity.OrderRequestEntity
import com.pharmacy.backend.order.entity.OrderRequestExecutionEntity
import com.pharmacy.backend.order.repository.OrderRequestExecutionRepository
import com.pharmacy.backend.order.repository.OrderRequestRepository
import com.pharmacy.backend.sales.entity.SalesTransactionDetailEntity
import java.time.Clock
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Every operation joins the posting transaction and serializes on the original order. */
@Service
@Transactional
class OrderExecutionService(
    private val orders: OrderRequestRepository,
    private val executions: OrderRequestExecutionRepository,
    private val accounts: AccountRepository,
    private val authorization: AuthorizationService,
    private val inserts: JpaInsertRepository,
    private val clock: Clock,
) {
    fun validateVisit(actor: ActorDto, orderId: UUID, accountId: UUID, variantId: UUID, quantity: Int) {
        val order = locked(actor.tenantId, orderId, accountId, variantId)
        val account = accounts.findByTenantIdAndId(actor.tenantId, accountId)
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
        authorization.requireOwnerOrAdmin(actor, account.ownerUserId)
        if (quantity < 0 || quantity > order.requestedQuantity - order.fulfilledQuantity) invalid()
    }

    fun reserve(actor: ActorDto, accountId: UUID, details: List<CourierRequestDetailEntity>) {
        val linked = details.filter { it.sourceOrderRequestId != null }
        lockAll(actor.tenantId, linked.map { it.sourceOrderRequestId!! })
        linked.forEach { detail ->
            val order = locked(actor.tenantId, detail.sourceOrderRequestId!!, accountId, detail.productVariantId)
            val account = accounts.findByTenantIdAndId(actor.tenantId, accountId)
                ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
            authorization.requireOwnerOrAdmin(actor, account.ownerUserId)
            if (executions.findByTenantIdAndCourierRequestDetailId(actor.tenantId, detail.id) != null) return@forEach
            val records = executions.findAllByTenantIdAndOrderRequestId(actor.tenantId, order.id)
            if (records.any { it.status == RESERVED } || detail.requestedQuantity <= 0 || detail.requestedQuantity > available(order, records)) invalid()
            val now = clock.instant()
            inserts.insert(OrderRequestExecutionEntity(UUID.randomUUID(), actor.tenantId, order.id, detail.id, null,
                detail.requestedQuantity, RESERVED, now, now))
            order.courierRequestId = detail.courierRequestId
            order.updatedAt = now
        }
    }

    fun fulfillVisit(tenantId: UUID, accountId: UUID, pairs: List<Pair<UUID, SalesTransactionDetailEntity>>) {
        lockAll(tenantId, pairs.map { it.first })
        pairs.forEach { (orderId, sale) ->
            val order = locked(tenantId, orderId, accountId, sale.productVariantId)
            val records = executions.findAllByTenantIdAndOrderRequestId(tenantId, orderId)
            records.find { it.salesTransactionDetailId == sale.id }?.let {
                if (it.status != FULFILLED || it.quantity != sale.quantity) invalid()
                return@forEach
            }
            if (sale.lineType != "sale" || sale.quantity <= 0 || sale.quantity > available(order, records)) invalid()
            val now = clock.instant()
            inserts.insert(OrderRequestExecutionEntity(UUID.randomUUID(), tenantId, orderId, null, sale.id, sale.quantity, FULFILLED, now, now))
            apply(order, sale.quantity, 0, sale.id)
        }
    }

    fun fulfillCourier(tenantId: UUID, accountId: UUID, details: List<CourierRequestDetailEntity>, salesByRequestDetail: Map<UUID, SalesTransactionDetailEntity>) {
        lockAll(tenantId, details.mapNotNull { it.sourceOrderRequestId })
        details.filter { it.sourceOrderRequestId != null }.forEach { detail ->
            val order = locked(tenantId, detail.sourceOrderRequestId!!, accountId, detail.productVariantId)
            val entry = executions.findByTenantIdAndCourierRequestDetailId(tenantId, detail.id) ?: invalid()
            val sale = salesByRequestDetail[detail.id]
            if (entry.status != RESERVED) {
                if (entry.status == FULFILLED && sale != null && sale.id == entry.salesTransactionDetailId && sale.quantity == entry.quantity) return@forEach
                if (entry.status == RELEASED && sale == null) return@forEach
                invalid()
            }
            if (sale == null) {
                entry.status = RELEASED
            } else {
                if (sale.lineType != "sale" || sale.quantity <= 0 || sale.quantity > entry.quantity || sale.productVariantId != order.productVariantId) invalid()
                entry.quantity = sale.quantity
                entry.salesTransactionDetailId = sale.id
                entry.status = FULFILLED
                apply(order, sale.quantity, sale.quantity, sale.id)
            }
            entry.updatedAt = clock.instant()
            if (order.courierRequestId == detail.courierRequestId) order.courierRequestId = null
        }
    }

    fun releaseCourier(tenantId: UUID, details: List<CourierRequestDetailEntity>) {
        lockAll(tenantId, details.mapNotNull { it.sourceOrderRequestId })
        details.filter { it.sourceOrderRequestId != null }.forEach { detail ->
            val order = orders.findForUpdate(tenantId, detail.sourceOrderRequestId!!) ?: invalid()
            val entry = executions.findByTenantIdAndCourierRequestDetailId(tenantId, detail.id) ?: invalid()
            if (entry.status == RELEASED) return@forEach
            if (entry.status != RESERVED) invalid()
            entry.status = RELEASED
            entry.updatedAt = clock.instant()
            if (order.courierRequestId == detail.courierRequestId) order.courierRequestId = null
            order.updatedAt = clock.instant()
        }
    }

    fun reverseSales(tenantId: UUID, detailIds: List<UUID>) {
        if (detailIds.isEmpty()) return
        val entries = executions.findAllByTenantIdAndSalesTransactionDetailIdIn(tenantId, detailIds)
        lockAll(tenantId, entries.map { it.orderRequestId })
        entries.forEach { entry ->
            if (entry.status == REVERSED) return@forEach
            if (entry.status != FULFILLED) invalid()
            val order = orders.findForUpdate(tenantId, entry.orderRequestId) ?: invalid()
            entry.status = REVERSED
            entry.updatedAt = clock.instant()
            apply(order, -entry.quantity, if (entry.courierRequestDetailId == null) 0 else -entry.quantity, null)
        }
    }

    private fun apply(order: OrderRequestEntity, delta: Int, courierDelta: Int, saleId: UUID?) {
        val fulfilled = Math.addExact(order.fulfilledQuantity, delta)
        if (fulfilled !in 0..order.requestedQuantity) invalid()
        order.fulfilledQuantity = fulfilled
        order.remainingQuantity = order.requestedQuantity - fulfilled
        order.courierFulfilledQuantity = Math.addExact(order.courierFulfilledQuantity, courierDelta)
        if (order.courierFulfilledQuantity < 0) invalid()
        order.fulfilledSalesTransactionDetailId = saleId
        order.status = when (fulfilled) { 0 -> "open"; order.requestedQuantity -> "fulfilled"; else -> "partially_fulfilled" }
        order.resolvedAt = clock.instant().takeIf { order.status == "fulfilled" }
        order.updatedAt = clock.instant()
    }

    private fun available(order: OrderRequestEntity, records: List<OrderRequestExecutionEntity>): Int =
        order.requestedQuantity - order.fulfilledQuantity - records.filter { it.status == RESERVED }.sumOf { it.quantity }
    private fun locked(tenantId: UUID, orderId: UUID, accountId: UUID, variantId: UUID): OrderRequestEntity {
        val order = orders.findForUpdate(tenantId, orderId) ?: throw BusinessException(ErrorCode.ORDER_REQUEST_NOT_FOUND)
        if (order.accountId != accountId || order.productVariantId != variantId || order.status !in setOf("open", "partially_fulfilled", "fulfilled")) invalid()
        return order
    }
    private fun lockAll(tenantId: UUID, ids: List<UUID>) { ids.distinct().sorted().forEach { orders.findForUpdate(tenantId, it) ?: throw BusinessException(ErrorCode.ORDER_REQUEST_NOT_FOUND) } }
    private fun invalid(): Nothing = throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
    private companion object { const val RESERVED = "reserved"; const val FULFILLED = "fulfilled"; const val RELEASED = "released"; const val REVERSED = "reversed" }
}
