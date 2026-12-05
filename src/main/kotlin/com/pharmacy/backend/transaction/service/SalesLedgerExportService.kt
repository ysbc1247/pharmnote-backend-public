package com.pharmacy.backend.transaction.service

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.transaction.dto.TransactionLedgerQuery
import com.pharmacy.backend.transaction.dto.TransactionLedgerSummary
import com.pharmacy.backend.transaction.repository.TransactionLedgerExportRepository
import com.pharmacy.backend.transaction.repository.TransactionLedgerRepository
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class SalesLedgerExportService(
    private val service: TransactionLedgerService,
    private val repository: TransactionLedgerRepository,
    private val exports: TransactionLedgerExportRepository,
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun write(actor: ActorDto, query: TransactionLedgerQuery, output: OutputStream): String {
        val (q, zone, p) = service.prepare(actor, query, false)
        val totals = repository.totals(p, false)
        val summary = repository.summary(p)
        val labels = exports.labels(p)
        val transactions = SalesLedgerWorkbook.names("거래내역", totals.count)
        val accountCount = exports.accountCount(p)
        val accountCapacity = SalesLedgerWorkbook.DATA_ROWS - 1 // Keep room for the final total.
        val accounts = SalesLedgerWorkbook.names("거래처별 잔액 요약", accountCount, accountCapacity)
        val lineCount = exports.lineCount(p)
        val lines = SalesLedgerWorkbook.names("품목 상세", lineCount)
        val timezone = ZoneId.of(zone)
        SalesLedgerWorkbook(output, listOf("요약") + transactions + accounts + lines).use { book ->
            book.sheet(0, listOf("항목", "값"), listOf(30, 90), filter = false)
            listOf(
                "조회 기간" to "${q.fromDate} ~ ${q.toDate}", "담당자" to labels.ownerName,
                "거래처" to labels.accountName, "거래처 검색" to q.search.ifBlank { "전체" },
                "거래 유형" to label(q.transactionType), "경로" to label(q.channel),
                "수금 방법" to label(q.paymentMethod), "상태" to label(q.status),
                "거래번호" to q.number.ifBlank { "전체" }, "시간대" to zone,
                "생성 시각" to Instant.now().atZone(timezone).toLocalDateTime(), "전체 건수" to totals.count,
                "조회 결과 합계 기준" to "모든 표시 필터를 적용한 전체 결과 (현재 페이지와 무관)",
                "조회 결과 판매액" to totals.saleAmount, "조회 결과 반품액" to totals.returnAmount,
                "조회 결과 수금액" to totals.paymentAmount, "조회 결과 조정금액" to totals.adjustmentAmount,
                "원장 잔액 기준" to "선택한 거래처의 전체 원장 (유형·경로·수금방법·상태·거래번호 표시 필터와 무관)",
                "원장 시작 잔액" to summary.openingBalance, "원장 기간 판매" to summary.saleAmount,
                "원장 기간 반품" to summary.returnAmount, "원장 기간 수금" to summary.paymentAmount,
                "원장 기간 조정 증감" to summary.adjustmentAmount, "원장 종료 잔액" to summary.closingBalance,
                "현재 잔액" to summary.currentBalance, "음수 잔액 안내" to "음수 잔액은 약국 예수금입니다.",
            ).forEach { (key, value) -> book.row(listOf(key, value), wrapColumn = if (value is String) 1 else null) }

            var count = 0L
            book.sheet(1, TRANSACTION_HEADERS, TRANSACTION_WIDTHS)
            repository.stream(p, false, ascending = true) { r ->
                if (count > 0 && count % SalesLedgerWorkbook.DATA_ROWS == 0L) {
                    book.sheet(1 + (count / SalesLedgerWorkbook.DATA_ROWS).toInt(), TRANSACTION_HEADERS, TRANSACTION_WIDTHS)
                }
                book.row(listOf(r.businessDate.atTime(r.occurredAt.atZone(timezone).toLocalTime()), r.accountName, r.accountCode,
                    label(r.transactionType), r.saleAmount, r.returnAmount, r.paymentAmount, r.adjustmentAmount,
                    r.balanceAfter, label(r.channel), label(r.paymentMethod), label(r.status), r.number, r.memo,
                    r.ownerName, r.currentOwnerName), cancelled = r.status in setOf("reversed", "cancelled") || r.originalId != null, wrapColumn = 13)
                count++
            }
            check(count == totals.count) { "Transaction export snapshot changed" }

            val accountStart = 1 + transactions.size
            book.sheet(accountStart, ACCOUNT_HEADERS, ACCOUNT_WIDTHS)
            count = 0
            exports.streamAccounts(p) { r ->
                if (count > 0 && count % accountCapacity == 0L) {
                    book.sheet(accountStart + (count / accountCapacity).toInt(), ACCOUNT_HEADERS, ACCOUNT_WIDTHS)
                }
                book.row(listOf(r.accountName, r.accountCode) + amounts(r.summary))
                count++
            }
            check(count == accountCount) { "Account export snapshot changed" }
            book.row(listOf("전체 합계", "") + amounts(summary), total = true)

            val lineStart = accountStart + accounts.size
            book.sheet(lineStart, LINE_HEADERS, LINE_WIDTHS)
            count = 0
            exports.streamLines(p) { r ->
                if (count > 0 && count % SalesLedgerWorkbook.DATA_ROWS == 0L) {
                    book.sheet(lineStart + (count / SalesLedgerWorkbook.DATA_ROWS).toInt(), LINE_HEADERS, LINE_WIDTHS)
                }
                book.row(listOf(r.number, r.businessDate.atTime(r.occurredAt.atZone(timezone).toLocalTime()), r.accountName, r.accountCode,
                    r.line.productName, r.line.variantName, label(r.line.action), r.line.quantity, r.line.bonusQuantity,
                    SalesLedgerWorkbook.UnitPrice(r.line.unitPrice), r.line.amount))
                count++
            }
            check(count == lineCount) { "Item export snapshot changed" }
        }
        val owner = labels.ownerName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').take(60).ifBlank { "담당자" }
        val date = DateTimeFormatter.BASIC_ISO_DATE
        return "거래처원장_${owner}_${q.fromDate!!.format(date)}-${q.toDate!!.format(date)}.xlsx"
    }

    private fun amounts(s: TransactionLedgerSummary) = listOf(s.openingBalance, s.saleAmount, s.returnAmount,
        s.paymentAmount, s.adjustmentAmount, s.closingBalance, s.currentBalance)

    private companion object {
        val TRANSACTION_HEADERS = listOf("거래일시", "거래처", "거래처 코드", "유형", "판매액", "반품액", "수금액", "조정금액",
            "거래 후 잔액", "경로", "수금방법", "상태", "거래번호", "메모", "거래 당시 담당자", "현재 약국 담당자")
        val TRANSACTION_WIDTHS = listOf(23, 24, 22, 14, 17, 17, 17, 17, 19, 14, 14, 13, 32, 48, 22, 22)
        val ACCOUNT_HEADERS = listOf("거래처", "거래처 코드", "기간 시작 잔액", "기간 판매", "기간 반품", "기간 수금", "조정 증감", "기간 종료 잔액", "현재 잔액")
        val ACCOUNT_WIDTHS = listOf(28, 24, 20, 20, 20, 20, 20, 20, 20)
        val LINE_HEADERS = listOf("거래번호", "거래일시", "거래처", "거래처 코드", "제품명", "규격", "구분", "수량", "증정수량", "단가", "금액")
        val LINE_WIDTHS = listOf(32, 23, 24, 22, 32, 28, 13, 14, 14, 18, 20)
        fun label(value: String?): String = when (value) {
            null -> ""; "all" -> "전체"; "sale" -> "판매"; "return" -> "반품"; "sale_return" -> "판매·반품"
            "sample" -> "샘플"; "payment" -> "수금"; "adjustment" -> "취소·조정"; "visit" -> "방문"
            "courier" -> "택배"; "vehicle_courier" -> "차량 택배"; "manual" -> "수동 등록"
            "cash" -> "현금"; "bank_transfer" -> "계좌 이체"; "card" -> "카드"; "other" -> "기타"
            "draft" -> "작성 중"; "posted" -> "확정"; "reversed" -> "취소됨"; "cancelled" -> "취소"
            else -> value
        }
    }
}
