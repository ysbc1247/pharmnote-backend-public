package com.pharmacy.backend.audit.service

import com.pharmacy.backend.audit.dto.AuditHistoryPageDto
import com.pharmacy.backend.audit.dto.AuditHistoryQueryDto
import com.pharmacy.backend.audit.dto.AuditHistoryScope
import com.pharmacy.backend.audit.repository.AuditHistoryRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuditQueryService(
    private val repository: AuditHistoryRepository,
    private val authorizationService: AuthorizationService,
    private val productManagementAuthorization: com.pharmacy.backend.common.security.ProductManagementAuthorizationService,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(actor: ActorDto, query: AuditHistoryQueryDto, productId: UUID? = null): AuditHistoryPageDto =
        listScoped(actor, query, productId?.let { AuditHistoryScope.Product(it) } ?: AuditHistoryScope.Global)

    @Transactional(readOnly = true)
    fun listForUser(actor: ActorDto, userId: UUID, query: AuditHistoryQueryDto): AuditHistoryPageDto =
        listScoped(actor, query, AuditHistoryScope.User(userId))

    private fun listScoped(actor: ActorDto, query: AuditHistoryQueryDto, scope: AuditHistoryScope): AuditHistoryPageDto {
        if (scope is AuditHistoryScope.Product) productManagementAuthorization.requireManage(actor)
        else authorizationService.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE)
        val scopeKey = when (scope) {
            AuditHistoryScope.Global -> "global"
            is AuditHistoryScope.Product -> {
                if (!repository.productExists(actor.tenantId, scope.id)) throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
                "product:${scope.id}"
            }
            is AuditHistoryScope.User -> {
                if (!repository.userExists(actor.tenantId, scope.id)) throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
                "user:${scope.id}"
            }
        }
        val zone = ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val to = query.to ?: LocalDate.now(clock.withZone(zone))
        val from = query.from ?: to.minusDays(6)
        if (query.size !in 1..100 || query.page != 0 || from > to || ChronoUnit.DAYS.between(from,to) >= 90) invalid()
        val context = "v1|${actor.tenantId}|$scopeKey|$from|$to"
        val bounds = from.atStartOfDay(zone).toInstant() to to.plusDays(1).atStartOfDay(zone).toInstant()
        val cursor = query.cursor?.let { encoded ->
            runCatching {
                require(encoded.length <= 1024)
                val parts = String(Base64.getUrlDecoder().decode(encoded), Charsets.UTF_8).split('|')
                require(parts.size == 7 && parts.take(5).joinToString("|") == context)
                val at = Instant.parse(parts[5])
                require(at >= bounds.first && at < bounds.second)
                at to UUID.fromString(parts[6])
            }.getOrElse { invalid() }
        }
        val fetched = repository.page(actor.tenantId,bounds.first,bounds.second,cursor?.first,cursor?.second,query.size+1,scope)
        val items = fetched.take(query.size)
        val next = if (fetched.size <= query.size) null else items.last().let {
            Base64.getUrlEncoder().withoutPadding().encodeToString("$context|${it.occurredAt}|${it.id}".toByteArray(Charsets.UTF_8))
        }
        return AuditHistoryPageDto(items,next,from,to,repository.restrictedAvailable(actor.tenantId,bounds.first,bounds.second,scope))
    }

    private fun invalid(): Nothing = throw BusinessException(
        ErrorCode.AUDIT_QUERY_INVALID,
    )
}
