package com.pharmacy.backend.order.service

import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.audit.dto.BusinessAuditAction
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.dto.PageQueryDto
import com.pharmacy.backend.common.dto.PageResultDto
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.order.dto.OrderRequestDto
import com.pharmacy.backend.order.dto.UpdateOrderRequestCommandDto
import com.pharmacy.backend.order.mapper.OrderRequestEntityMapper
import com.pharmacy.backend.order.repository.OrderRequestRepository
import java.time.Clock
import java.util.UUID
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class OrderRequestService(
    private val orderRequestRepository: OrderRequestRepository,
    private val accountRepository: AccountRepository,
    private val orderRequestEntityMapper: OrderRequestEntityMapper,
    private val authorizationService: AuthorizationService,
    private val securityAuditService: SecurityAuditService,
    private val clock: Clock,
    private val orderOverviewRepository: com.pharmacy.backend.order.repository.OrderOverviewRepository,
) {

    @Transactional(readOnly = true)
    fun overview(actor: ActorDto, query: com.pharmacy.backend.order.dto.OrderOverviewQueryDto): com.pharmacy.backend.order.dto.OrderOverviewDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        if (query.status !in setOf("pending", "fulfilled", "all") || query.from != null && query.to != null && query.from > query.to) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        if (query.accountId != null) getAuthorizedAccount(actor, query.accountId)
        return orderOverviewRepository.overview(actor, query)
    }

    @Transactional(readOnly = true)
    fun list(
        actor: ActorDto,
        accountId: UUID,
        query: PageQueryDto,
    ): PageResultDto<OrderRequestDto> {
        getAuthorizedAccount(actor, accountId)
        val page = orderRequestRepository.findAllByTenantIdAndAccountId(
            actor.tenantId,
            accountId,
            PageRequest.of(
                query.page,
                query.size,
                Sort.by(Sort.Direction.DESC, "requestedAt", "id"),
            ),
        )
        return PageResultDto(
            items = page.content.map(orderRequestEntityMapper::toDto),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional
    fun update(command: UpdateOrderRequestCommandDto): OrderRequestDto {
        val request = orderRequestRepository.findForUpdate(
            command.actor.tenantId,
            command.requestId,
        ) ?: throw BusinessException(ErrorCode.ORDER_REQUEST_NOT_FOUND)
        getAuthorizedAccount(command.actor, request.accountId)
        if (
            command.fulfilledQuantity != request.fulfilledQuantity ||
            command.status != request.status ||
            command.fulfilledQuantity < 0 ||
            command.fulfilledQuantity > request.requestedQuantity ||
            command.fulfillmentMethod?.let { it !in FULFILLMENT_METHODS } == true ||
            command.status !in STATUSES ||
            !statusMatches(command, request.requestedQuantity)
        ) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val now = clock.instant()
        request.fulfilledQuantity = command.fulfilledQuantity
        request.remainingQuantity = request.requestedQuantity - request.fulfilledQuantity
        request.fulfillmentMethod = command.fulfillmentMethod ?: request.fulfillmentMethod
        request.status = command.status
        request.resolvedAt = now.takeIf {
            command.status == FULFILLED || command.status == CANCELLED
        }
        request.note = command.note?.trim()?.takeIf(String::isNotBlank)
        request.updatedAt = now
        securityAuditService.record(
            SecurityAuditCommandDto(
                tenantId = command.actor.tenantId,
                actorUserId = command.actor.userId,
                action = BusinessAuditAction.ORDER_REQUEST_UPDATED.code,
                entityType = "order_request",
                entityId = request.id,
            ),
        )
        return orderRequestEntityMapper.toDto(request)
    }

    private fun getAuthorizedAccount(actor: ActorDto, accountId: UUID) =
        accountRepository.findByTenantIdAndId(actor.tenantId, accountId)
            ?.also {
                authorizationService.requireAnyRole(
                    actor,
                    AuthorizationService.ADMIN_ROLE,
                    AuthorizationService.SALES_REP_ROLE,
                )
                authorizationService.requireOwnerOrAdmin(actor, it.ownerUserId)
            }
            ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)

    private fun statusMatches(
        command: UpdateOrderRequestCommandDto,
        requestedQuantity: Int,
    ): Boolean =
        when (command.status) {
            OPEN -> command.fulfilledQuantity == 0
            PARTIAL -> command.fulfilledQuantity in 1 until requestedQuantity
            FULFILLED -> command.fulfilledQuantity == requestedQuantity
            CANCELLED -> command.fulfillmentMethod == "cancelled"
            else -> false
        }

    private companion object {
        const val OPEN = "open"
        const val PARTIAL = "partially_fulfilled"
        const val FULFILLED = "fulfilled"
        const val CANCELLED = "cancelled"
        val STATUSES = setOf(OPEN, PARTIAL, FULFILLED, CANCELLED)
        val FULFILLMENT_METHODS = setOf("revisit", "courier", "undecided", "cancelled")
    }
}
