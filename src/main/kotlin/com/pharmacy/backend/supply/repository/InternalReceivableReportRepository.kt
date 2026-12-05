package com.pharmacy.backend.supply.repository

import com.pharmacy.backend.supply.dto.*
import java.math.BigDecimal
import java.sql.ResultSet
import java.util.UUID
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class InternalReceivableReportRepository(private val jdbc: NamedParameterJdbcTemplate) {
    private val sql=ClassPathResource("queries/internal-receivables.sql").inputStream.bufferedReader().use { it.readText() }
    fun ownerCount(p:MapSqlParameterSource)=jdbc.queryForObject(sql+"SELECT COUNT(*) FROM owners",p,Long::class.java)!!
    fun owner(p:MapSqlParameterSource,id:UUID):InternalReceivableOwnerRow? = jdbc.query(sql+"SELECT * FROM owners WHERE id=:accountId",MapSqlParameterSource(p.values).addValue("accountId",id),::owner).singleOrNull()
    fun owners(p:MapSqlParameterSource,sort:String):List<InternalReceivableOwnerRow> = jdbc.query(sql+"SELECT * FROM owners "+order(sort)+" LIMIT :limit OFFSET :offset",p,::owner)
    fun summary(p:MapSqlParameterSource):InternalReceivableSummary=jdbc.queryForObject(sql+"""
      SELECT COALESCE(SUM(current_balance),0) current_balance,COUNT(*) FILTER(WHERE current_balance>0) positive_count,
       COALESCE(SUM(opening_balance),0) opening_balance,COALESCE(SUM(increase_amount),0) increase_amount,
       COALESCE(SUM(cancellation_amount),0) cancellation_amount,COALESCE(SUM(closing_balance),0) closing_balance FROM owners
    """,p) { r,_ -> InternalReceivableSummary(r.getBigDecimal("current_balance"),r.getLong("positive_count"),
        r.getBigDecimal("opening_balance"),r.getBigDecimal("increase_amount"),r.getBigDecimal("cancellation_amount"),r.getBigDecimal("closing_balance")) }!!
    fun totals(p:MapSqlParameterSource):Pair<Long,BigDecimal> = jdbc.queryForObject(sql+"SELECT COUNT(*) n,COALESCE(SUM(amount_delta),0) delta FROM visible",p) { r,_ -> r.getLong("n") to r.getBigDecimal("delta") }!!
    fun entries(p:MapSqlParameterSource,sort:String):List<InternalReceivableEntryRow> = jdbc.query(sql+"SELECT * FROM visible "+entryOrder(sort)+" LIMIT :limit OFFSET :offset",p,::entry)
    fun stream(p:MapSqlParameterSource,owners:Boolean,sort:String,consume:(Any)->Unit) {
        jdbc.execute(sql+"SELECT * FROM "+(if(owners) "owners "+order(sort) else "visible "+entryOrder(sort)),p,
            org.springframework.jdbc.core.PreparedStatementCallback<Unit> { statement ->
                statement.fetchSize=250
                statement.executeQuery().use { rs -> while(rs.next()) consume(if(owners) owner(rs,0) else entry(rs,0)) }
            })
    }
    fun optionCount(tenant:UUID,search:String):Long = jdbc.queryForObject("""SELECT COUNT(*) FROM supplier_payable_account a LEFT JOIN application_user u ON u.tenant_id=a.tenant_id AND u.user_id=a.responsible_user_id WHERE a.tenant_id=:tenant AND a.settlement_account_type='tenant_internal_receivable' AND (:search='' OR POSITION(LOWER(:search) IN LOWER(COALESCE(u.name,'')))>0)""",MapSqlParameterSource("tenant",tenant).addValue("search",search),Long::class.java)!!
    fun options(tenant:UUID,search:String,page:Int,size:Int):List<InternalReceivableOwnerRow> {
        val p=MapSqlParameterSource("tenant",tenant).addValue("owner",null).addValue("search",search).addValue("balance","all")
            .addValue("channel","all").addValue("type","all").addValue("number","")
            .addValue("start",java.sql.Timestamp.from(java.time.Instant.EPOCH)).addValue("end",java.sql.Timestamp.from(java.time.Instant.EPOCH))
            .addValue("limit",size).addValue("offset",page.toLong()*size)
        return jdbc.query(sql+"SELECT * FROM owners ORDER BY responsible_name,id LIMIT :limit OFFSET :offset",p,::owner)
    }
    private fun owner(r:ResultSet,unused:Int)=InternalReceivableOwnerRow(r.uuid("id")!!,r.uuid("responsible_user_id")!!,
        r.getString("responsible_name"),r.getString("user_status"),r.getBigDecimal("current_balance"),r.getBigDecimal("opening_balance"),
        r.getBigDecimal("increase_amount"),r.getBigDecimal("cancellation_amount"),r.getBigDecimal("closing_balance"),r.getTimestamp("updated_at").toInstant())
    private fun entry(r:ResultSet,unused:Int)=InternalReceivableEntryRow(r.uuid("supplier_payable_ledger_id")!!,
        r.uuid("supplier_payable_account_id")!!,r.getString("responsible_name"),r.getTimestamp("created_at").toInstant(),
        r.getString("entry_type"),r.getString("supply_channel"),r.getString("courier_request_no")?:r.getString("internal_supply_no"),
        r.uuid("source_internal_supply_id"),r.uuid("courier_request_id"),r.uuid("statement_id"),r.uuid("reversal_of_supplier_payable_ledger_id"),
        r.uuid("original_supply_id"),r.getString("original_number"),r.getBigDecimal("goods_settlement_amount"),r.getBigDecimal("shipping_fee"),
        r.getBigDecimal("amount_delta"),r.getBigDecimal("balance_after"),r.getString("actor_name"),r.getString("remark"))
    private fun ResultSet.uuid(c:String)=getObject(c,UUID::class.java)
    private fun order(sort:String)=when(sort) { "balance_asc" -> "ORDER BY current_balance,id"; "balance_desc" -> "ORDER BY current_balance DESC,id"; "updated_asc" -> "ORDER BY updated_at,id"; else -> "ORDER BY updated_at DESC,id" }
    private fun entryOrder(sort:String)=if(sort=="updated_asc") "ORDER BY created_at,ledger_sequence_no,supplier_payable_ledger_id" else "ORDER BY created_at DESC,ledger_sequence_no DESC,supplier_payable_ledger_id DESC"
}
