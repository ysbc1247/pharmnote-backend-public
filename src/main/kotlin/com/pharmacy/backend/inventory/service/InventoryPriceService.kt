package com.pharmacy.backend.inventory.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.inventory.dto.*
import com.pharmacy.backend.inventory.repository.InventoryPriceRepository
import com.pharmacy.backend.tenant.service.TenantService
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class InventoryPriceService(private val repository: InventoryPriceRepository, private val authorization: AuthorizationService,
    private val tenants: TenantService, private val clock: Clock) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun summaries(actor: ActorDto, variants: List<UUID>): InventoryPriceSummaries {
        val (zone, today) = context(actor)
        if (variants.isEmpty() || variants.size > 100) invalid()
        val unique = variants.distinct()
        val items = repository.summaries(parameters(actor).addValue("today", today).addValue("variants", unique))
        if (items.size != unique.size) throw BusinessException(ErrorCode.ACCESS_DENIED)
        return InventoryPriceSummaries(today, zone, items)
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun history(actor: ActorDto, variant: UUID, kind: String, query: InventoryPriceHistoryQuery): InventoryPriceHistoryPage {
        val (zone, today) = context(actor)
        val types = when (kind) {
            "company" -> setOf("all", "direct", "warehouse_receipt", "car_receipt", "courier_direct")
            "personal" -> setOf("all", "direct", "warehouse_receipt", "car_receipt", "courier_direct", "internal_supply")
            "sales" -> setOf("all", "visit", "courier", "vehicle_courier", "manual")
            else -> invalid()
        }
        if (query.period !in setOf("recent", "all", "custom") || query.transactionType !in types || query.page !in 0..1_000_000 ||
            query.size !in 1..100 || query.search.length > 100 ||
            (query.period == "custom" && (query.fromDate == null || query.toDate == null))) invalid()
        val first = LocalDate.of(1900, 1, 1)
        val last = LocalDate.of(9999, 12, 31)
        val from = when (query.period) { "all" -> first; "custom" -> query.fromDate!!; else -> today.minusMonths(3).plusDays(1) }
        val to = when (query.period) { "all" -> last; "custom" -> query.toDate!!; else -> today }
        if (from > to || from < first || to > last) invalid()
        val p = parameters(actor).addValue("today", today).addValue("variants", listOf(variant)).addValue("variant", variant)
            .addValue("kind", kind).addValue("fromDate", from).addValue("toDate", to)
            .addValue("search", query.search.trim()).addValue("type", query.transactionType)
            .addValue("limit", query.size).addValue("offset", query.page.toLong() * query.size)
        val product = repository.summaries(p).singleOrNull() ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        val count = repository.count(p)
        return InventoryPriceHistoryPage(product, kind, from.takeUnless { query.period == "all" }, to.takeUnless { query.period == "all" },
            zone, repository.history(p, product.unitCode), query.page, query.size, count, (count + query.size - 1) / query.size)
    }

    private fun context(actor: ActorDto): Pair<String, LocalDate> {
        authorization.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val zone = tenants.getActiveTenant(actor.tenantId).timezone
        return zone to LocalDate.now(clock.withZone(ZoneId.of(zone)))
    }
    private fun parameters(actor: ActorDto) = MapSqlParameterSource().addValue("tenant", actor.tenantId).addValue("actor", actor.userId)
    private fun invalid(): Nothing = throw BusinessException(ErrorCode.VALIDATION_FAILED)
}
