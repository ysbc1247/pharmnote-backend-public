package com.pharmacy.backend.purchaserequest.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestHistoryPageDto
import com.pharmacy.backend.purchaserequest.repository.PurchaseRequestHistoryRepository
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
class PurchaseRequestHistoryService(
    private val requestService: PurchaseRequestService,
    private val repository: PurchaseRequestHistoryRepository,
    private val tenantService: TenantService,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(actor: ActorDto, requestId: UUID, from: LocalDate?, to: LocalDate?, cursor: String?, size: Int): PurchaseRequestHistoryPageDto {
        requestService.requireHistoryAccess(actor,requestId)
        val zone=ZoneId.of(tenantService.getActiveTenant(actor.tenantId).timezone)
        val end=to ?: LocalDate.now(clock.withZone(zone))
        val start=from ?: end.minusDays(6)
        if (size !in 1..100 || start>end || ChronoUnit.DAYS.between(start,end)>=90) invalid()
        val after=start.atStartOfDay(zone).toInstant()
        val until=end.plusDays(1).atStartOfDay(zone).toInstant()
        val context="v1|${actor.tenantId}|$requestId|$start|$end"
        val before=cursor?.let { encoded -> runCatching {
            require(encoded.length<=1024)
            val parts=String(Base64.getUrlDecoder().decode(encoded),Charsets.UTF_8).split('|')
            require(parts.size==7 && parts.take(5).joinToString("|")==context)
            val at=Instant.parse(parts[5]); require(at>=after && at<until)
            at to UUID.fromString(parts[6])
        }.getOrElse { invalid() } }
        val rows=repository.page(actor.tenantId,requestId,after,until,before?.first,before?.second,size+1)
        val items=rows.take(size)
        val next=if(rows.size<=size) null else items.last().let {
            Base64.getUrlEncoder().withoutPadding().encodeToString("$context|${it.occurredAt}|${it.id}".toByteArray(Charsets.UTF_8))
        }
        return PurchaseRequestHistoryPageDto(items,next,start,end)
    }

    private fun invalid(): Nothing=throw BusinessException(ErrorCode.AUDIT_QUERY_INVALID)
}
