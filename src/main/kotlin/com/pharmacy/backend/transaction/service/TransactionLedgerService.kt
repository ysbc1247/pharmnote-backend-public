package com.pharmacy.backend.transaction.service

import com.pharmacy.backend.account.repository.AccountRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.tenant.service.TenantService
import com.pharmacy.backend.transaction.dto.*
import com.pharmacy.backend.transaction.repository.TransactionLedgerRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class TransactionLedgerService(
    private val repository: TransactionLedgerRepository,
    private val accounts: AccountRepository,
    private val authorization: AuthorizationService,
    private val tenants: TenantService,
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun list(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean): TransactionLedgerPage {
        val (q, zone, p) = prepare(actor, query, purchase)
        val totals = repository.totals(p, purchase)
        return TransactionLedgerPage(repository.rows(p, purchase), q.page, q.size, totals.count,
            (totals.count + q.size - 1) / q.size, q.fromDate!!, q.toDate!!, zone, Instant.now(), totals,
            if (purchase) null else repository.summary(p))
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun detail(actor: ActorDto, kind: String, id: UUID): TransactionLedgerDetail {
        if (kind !in setOf("sale", "payment", "ledger", "purchase")) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val (_, _, p) = prepare(actor, TransactionLedgerQuery(fromDate = FIRST_DATE, toDate = LAST_DATE), kind == "purchase")
        val row = repository.detail(p, kind, id) ?: throw BusinessException(ErrorCode.ACCESS_DENIED)
        return TransactionLedgerDetail(row, repository.lines(p, kind), repository.links(p, row))
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun options(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean): TransactionLedgerOptions {
        val (_, zone, p) = prepare(actor, query, purchase)
        val locked = AuthorizationService.ADMIN_ROLE !in actor.roles
        val choices = repository.options(p, purchase)
        return TransactionLedgerOptions(zone, LocalDate.now(ZoneId.of(zone)), locked, choices[0], choices[1], choices[2], choices[3])
    }

    internal fun prepare(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean): Triple<TransactionLedgerQuery, String, MapSqlParameterSource> {
        authorization.requireAnyRole(actor, AuthorizationService.ADMIN_ROLE, AuthorizationService.SALES_REP_ROLE)
        val admin = AuthorizationService.ADMIN_ROLE in actor.roles
        if (!admin && query.ownerId != null && query.ownerId != actor.userId) throw BusinessException(ErrorCode.ACCESS_DENIED)
        query.accountId?.let { id ->
            val account = accounts.findByTenantIdAndId(actor.tenantId, id) ?: throw BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)
            authorization.requireOwnerOrAdmin(actor, account.ownerUserId)
        }
        val zone = tenants.getActiveTenant(actor.tenantId).timezone
        val today = LocalDate.now(ZoneId.of(zone))
        val q = query.copy(fromDate = query.fromDate ?: today.withDayOfMonth(1), toDate = query.toDate ?: today.withDayOfMonth(today.lengthOfMonth()),
            ownerId = if (admin) query.ownerId else actor.userId, search = query.search.trim(), number = query.number.trim())
        val types = if (purchase) setOf("all", "direct", "warehouse_receipt", "car_receipt", "courier_direct")
            else setOf("all", "sale", "return", "sale_return", "sample", "payment", "adjustment")
        if (q.fromDate!! > q.toDate!! || q.fromDate < FIRST_DATE || q.toDate > LAST_DATE ||
            q.page !in 0..1_000_000 || q.size !in 1..100 || q.search.length > 100 || q.number.length > 100 ||
            q.transactionType !in types || q.channel !in setOf("all", "visit", "courier", "vehicle_courier", "manual") ||
            q.paymentMethod !in setOf("all", "cash", "bank_transfer", "card", "other") ||
            q.status !in setOf("all", "draft", "posted", "reversed", "cancelled")) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val p = MapSqlParameterSource().addValue("tenant", actor.tenantId).addValue("actor", actor.userId)
            .addValue("isAdmin", admin).addValue("owner", q.ownerId).addValue("account", q.accountId)
            .addValue("supplier", q.supplierId).addValue("location", q.locationId).addValue("zone", zone)
            .addValue("fromDate", q.fromDate).addValue("toDate", q.toDate).addValue("search", q.search)
            .addValue("number", q.number).addValue("type", q.transactionType).addValue("channel", q.channel)
            .addValue("method", q.paymentMethod).addValue("status", q.status).addValue("limit", q.size)
            .addValue("offset", q.page.toLong() * q.size)
        return Triple(q, zone, p)
    }

    companion object {
        private val FIRST_DATE = LocalDate.of(1900, 1, 1)
        private val LAST_DATE = LocalDate.of(9999, 12, 31)
    }
}
