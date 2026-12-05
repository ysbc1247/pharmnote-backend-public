package com.pharmacy.backend.payment.service

import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.payment.dto.PaymentHistoryDto
import com.pharmacy.backend.payment.dto.PaymentHistoryQueryDto
import com.pharmacy.backend.payment.repository.PaymentHistoryRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class PaymentHistoryService(
    private val repository: PaymentHistoryRepository,
    private val accountRepository: AccountRepository,
    private val authorizationService: AuthorizationService,
    private val tenantService: TenantService,
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun list(actor: ActorDto, query: PaymentHistoryQueryDto): PaymentHistoryDto {
        authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        if (query.toDate < query.fromDate || ChronoUnit.DAYS.between(query.fromDate, query.toDate) > 366 ||
            query.limit !in 1..100 || query.search.orEmpty().length > 100 ||
            query.channel !in setOf("all", "visit_sale", "courier_sale", "manual_sale", "other_sale") ||
            query.sourceType !in setOf("all", "visit_sale", "courier_sale", "other_sale", "standalone")) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED)
        }
        query.accountId?.let { id ->
            val account = accountRepository.findByTenantIdAndId(actor.tenantId, id)
                ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
            authorizationService.requireOwnerOrAdmin(actor, account.ownerUserId)
        }
        val cursor = query.cursor?.let {
            try {
                require(it.length <= 256)
                val parts = String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8).split('|')
                require(parts.size == 2)
                Instant.parse(parts[0]) to UUID.fromString(parts[1])
            } catch (_: Exception) { throw BusinessException(ErrorCode.VALIDATION_FAILED) }
        }
        val zone = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val (rows, amount, count) = repository.read(
            actor.tenantId, actor.userId.takeUnless { AuthorizationService.ADMIN_ROLE in actor.roles },
            query.fromDate.atStartOfDay(zone).toInstant(), query.toDate.plusDays(1).atStartOfDay(zone).toInstant(),
            query.channel, query.accountId, query.search.orEmpty().trim(), query.sourceType,
            cursor?.first, cursor?.second, query.limit,
        )
        val items = rows.take(query.limit)
        val next = if (rows.size > query.limit) items.last().let {
            Base64.getUrlEncoder().withoutPadding().encodeToString("${it.paidAt}|${it.paymentId}".toByteArray(Charsets.UTF_8))
        } else null
        return PaymentHistoryDto(items, amount, count, next)
    }
}
