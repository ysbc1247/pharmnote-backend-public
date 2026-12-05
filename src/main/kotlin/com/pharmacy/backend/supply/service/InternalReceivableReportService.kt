package com.pharmacy.backend.supply.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.AuthorizationService
import com.pharmacy.backend.supply.dto.*
import com.pharmacy.backend.supply.repository.InternalReceivableReportRepository
import com.pharmacy.backend.tenant.service.TenantService
import com.pharmacy.backend.transaction.service.LedgerWorkbook
import java.io.OutputStream
import java.sql.Timestamp
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class InternalReceivableReportService(private val repository:InternalReceivableReportRepository,
    private val tenants:TenantService,private val authorization:AuthorizationService,private val clock:Clock) {
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    fun report(actor:ActorDto,query:InternalReceivableQuery):InternalReceivableReport {
        val (q,zone,p)=prepare(actor,query)
        val count=repository.ownerCount(p); val totals=repository.totals(p)
        return InternalReceivableReport(repository.owners(p,q.sort),q.page,q.size,count,(count+q.size-1)/q.size,
            repository.summary(p),totals.first,totals.second,q.fromDate!!,q.toDate!!,zone,clock.instant())
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    fun ledger(actor:ActorDto,accountId:UUID,query:InternalReceivableQuery):InternalReceivableEntryPage {
        val (q,zone,p)=prepare(actor,query)
        val selected=repositoryOwner(actor,accountId,q)
        val (_,_,selectedParams)=prepare(actor,q.copy(ownerId=selected.responsibleUserId))
        val totals=repository.totals(selectedParams)
        return InternalReceivableEntryPage(repository.entries(selectedParams,q.sort),q.page,q.size,totals.first,
            (totals.first+q.size-1)/q.size,totals.second,selected,zone,clock.instant())
    }
    private fun repositoryOwner(actor:ActorDto,accountId:UUID,q:InternalReceivableQuery):InternalReceivableOwnerRow {
        val (_,_,p)=prepare(actor,q)
        return repository.owner(p,accountId) ?: throw BusinessException(ErrorCode.RESOURCE_NOT_FOUND)
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    fun options(actor:ActorDto,search:String,page:Int,size:Int):com.pharmacy.backend.common.dto.PageResultDto<InternalReceivableOwnerRow> {
        authorization.requireAnyRole(actor,AuthorizationService.ADMIN_ROLE)
        if(page !in 0..1_000_000 || size !in 1..100 || search.length>100) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val count=repository.optionCount(actor.tenantId,search.trim())
        return com.pharmacy.backend.common.dto.PageResultDto(repository.options(actor.tenantId,search.trim(),page,size),page,size,count,((count+size-1)/size).toInt())
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    fun export(actor:ActorDto,query:InternalReceivableQuery,scope:String,accountId:UUID?,output:OutputStream) {
        if(scope !in setOf("owners","ledger")) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        var effective=query
        if(accountId!=null) effective=query.copy(ownerId=repositoryOwner(actor,accountId,query).responsibleUserId)
        val (q,zone,p)=prepare(actor,effective)
        val summary=repository.summary(p);val totals=repository.totals(p)
        val count=if(scope=="owners") repository.ownerCount(p) else totals.first
        val sheets=maxOf(1L,(count+999_999)/1_000_000).toInt()
        LedgerWorkbook(output,listOf("조건 및 요약")+(1..sheets).map { "${if(scope=="owners") "담당자" else "원장"} $it" }).use { book ->
            book.sheet(0);book.row(listOf("항목","값"));book.row(listOf("내보내기 범위",scope));book.row(listOf("회사 시간대",zone))
            book.row(listOf("생성 시각",clock.instant().toString()));book.row(listOf("조회 조건",q.copy(page=0).toString()))
            book.row(listOf("전체 건수",count));book.row(listOf("현재 잔액",summary.currentBalance));book.row(listOf("기간 시작 잔액",summary.openingBalance))
            book.row(listOf("기간 발생액",summary.increaseAmount));book.row(listOf("기간 취소액 (차감)",summary.cancellationAmount));book.row(listOf("기간 종료 잔액",summary.closingBalance))
            book.row(listOf("조회 원장 건수",totals.first));book.row(listOf("조회 원장 증감",totals.second))
            val headers=if(scope=="owners") listOf("담당자","상태","기간 시작 잔액","기간 발생액","기간 취소액","기간 종료 잔액","현재 잔액","최근 반영")
                else listOf("반영일","반영시각","담당자","유형","경로","문서번호","상품 정산액","배송비","증감","반영 후 잔액","처리자","메모","원거래 번호")
            var n=0L;book.sheet(1);book.row(headers)
            repository.stream(p,scope=="owners",q.sort) { row ->
                if(n>0 && n%1_000_000==0L) { book.sheet((n/1_000_000).toInt()+1);book.row(headers) }
                book.row(when(row) {
                    is InternalReceivableOwnerRow -> listOf(row.responsibleUserName?:"기록 없음",row.userStatus,row.openingBalance,row.increaseAmount,row.cancellationAmount,row.closingBalance,row.currentBalance,row.updatedAt.toString())
                    is InternalReceivableEntryRow -> listOf(row.occurredAt.atZone(ZoneId.of(zone)).toLocalDate(),row.occurredAt.atZone(ZoneId.of(zone)).toLocalTime().toString(),row.responsibleUserName,
                        if(row.originalLedgerId!=null || row.entryType in setOf("reversal","internal_supply_reversal")) "취소" else "발생",row.channel,row.number?:"기록 없음",row.goodsSettlementAmount?:"기록 없음",row.shippingFee?:"기록 없음",
                        row.amountDelta,row.balanceAfter,row.actorName?:"기록 없음",row.remark,row.originalNumber)
                    else -> error("Unexpected export row")
                });n++
            };check(n==count)
        }
    }
    private fun prepare(actor:ActorDto,query:InternalReceivableQuery):Triple<InternalReceivableQuery,String,MapSqlParameterSource> {
        authorization.requireAnyRole(actor,AuthorizationService.ADMIN_ROLE)
        val zone=tenants.getActiveTenant(actor.tenantId).timezone;val today=LocalDate.now(clock.withZone(ZoneId.of(zone)))
        val q=query.copy(fromDate=query.fromDate?:today.withDayOfMonth(1),toDate=query.toDate?:today.withDayOfMonth(today.lengthOfMonth()),search=query.search.trim(),number=query.number.trim())
        if(q.fromDate!!>q.toDate!! || q.fromDate.year<1900 || q.toDate.year>9998 || q.page !in 0..1_000_000 || q.size !in 1..100 ||
            q.search.length>100 || q.number.length>100 || q.balance !in setOf("all","positive","zero","negative") ||
            q.channel !in setOf("all","vehicle_transfer","account_direct_courier") || q.entryType !in setOf("all","increase","reversal") ||
            q.sort !in setOf("updated_desc","updated_asc","balance_desc","balance_asc")) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val p=MapSqlParameterSource("tenant",actor.tenantId).addValue("owner",q.ownerId).addValue("balance",q.balance)
            .addValue("channel",q.channel).addValue("type",q.entryType).addValue("search",q.search).addValue("number",q.number)
            .addValue("start",Timestamp.from(q.fromDate.atStartOfDay(ZoneId.of(zone)).toInstant()))
            .addValue("end",Timestamp.from(q.toDate.plusDays(1).atStartOfDay(ZoneId.of(zone)).toInstant()))
            .addValue("limit",q.size).addValue("offset",q.page.toLong()*q.size)
        return Triple(q,zone,p)
    }
}
