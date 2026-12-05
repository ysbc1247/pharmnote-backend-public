package com.pharmacy.backend.transaction.service

import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.transaction.dto.*
import com.pharmacy.backend.transaction.repository.TransactionLedgerRepository
import java.io.OutputStream
import java.time.Instant
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class TransactionLedgerExportService(
    private val service: TransactionLedgerService,
    private val repository: TransactionLedgerRepository,
    private val salesExport: SalesLedgerExportService,
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun write(actor: ActorDto, query: TransactionLedgerQuery, purchase: Boolean, output: OutputStream): String {
        if (!purchase) return salesExport.write(actor, query, output)
        val (q, zone, p) = service.prepare(actor, query, purchase)
        val totals = repository.totals(p, purchase)
        val summary = if (purchase) null else repository.summary(p)
        val sheets = maxOf(1L, (totals.count + SHEET_ROWS - 1) / SHEET_ROWS).toInt()
        LedgerWorkbook(output, listOf("조회 조건 및 합계") + (1..sheets).map { "거래 $it" }).use { book ->
            book.sheet(0)
            book.row(listOf("항목", "값"))
            book.row(listOf("회사 시간대", zone)); book.row(listOf("생성 시각", Instant.now().toString()))
            book.row(listOf("시작일", q.fromDate)); book.row(listOf("종료일", q.toDate))
            book.row(listOf("조회 조건", q.copy(page = 0).toString())); book.row(listOf("전체 건수", totals.count))
            book.row(listOf("조회 결과 판매액", totals.saleAmount)); book.row(listOf("조회 결과 반품액", totals.returnAmount))
            book.row(listOf("조회 결과 수금액", totals.paymentAmount)); book.row(listOf("조회 결과 조정 증감", totals.adjustmentAmount))
            book.row(listOf("조회 결과 매입액", totals.purchaseAmount)); book.row(listOf("조회 결과 매입 반품액", totals.purchaseReturnAmount))
            book.row(listOf("조회 결과 순매입액", totals.netPurchaseAmount))
            summary?.let {
                book.row(listOf("원장 시작 잔액", it.openingBalance)); book.row(listOf("원장 기간 판매", it.saleAmount))
                book.row(listOf("원장 기간 반품", it.returnAmount)); book.row(listOf("원장 기간 수금", it.paymentAmount))
                book.row(listOf("원장 기간 조정 증감", it.adjustmentAmount)); book.row(listOf("원장 종료 잔액", it.closingBalance))
                book.row(listOf("현재 잔액", it.currentBalance))
            }
            var count = 0L
            book.sheet(1); book.row(HEADERS)
            repository.stream(p, purchase) { r ->
                if (count > 0 && count % SHEET_ROWS == 0L) { book.sheet((count / SHEET_ROWS).toInt() + 1); book.row(HEADERS) }
                book.row(listOf(r.businessDate, r.occurredAt.atZone(java.time.ZoneId.of(zone)).toLocalTime().toString(), r.number,
                    r.accountName, r.accountCode, r.ownerName, r.currentOwnerName, label(r.transactionType), label(r.channel), label(r.paymentMethod),
                    r.saleAmount, r.returnAmount, r.paymentAmount, r.adjustmentAmount, r.balanceAfter, label(r.status), r.memo,
                    r.supplierName, r.supplierCode, r.locationName, r.requestNumber, r.purchaseAmount, r.purchaseReturnAmount, r.netPurchaseAmount))
                count++
            }
            check(count == totals.count) { "Transaction export snapshot changed" }
        }
        return "pharmnote-purchases.xlsx"
    }

    private companion object {
        fun label(value: String?): String? = when (value) {
            "sale" -> "판매"; "return" -> "반품"; "sale_return" -> "판매·반품"; "sample" -> "샘플"
            "payment" -> "수금"; "adjustment" -> "취소·조정"; "visit" -> "방문"; "courier" -> "택배"
            "vehicle_courier" -> "차량 택배"; "manual" -> "수동 등록"; "direct" -> "직접 매입"
            "warehouse_receipt" -> "공통 창고 입고"; "car_receipt" -> "차량 입고"; "courier_direct" -> "약국 직송"
            "cash" -> "현금"; "bank_transfer" -> "계좌 이체"; "card" -> "카드"; "other" -> "기타"
            "draft" -> "작성 중"; "posted" -> "확정"; "reversed" -> "취소됨"; "cancelled" -> "취소"
            else -> value
        }
        const val SHEET_ROWS = 1_000_000L
        val HEADERS = listOf("거래일", "거래시각", "거래번호", "거래처", "거래처 코드", "거래 당시 담당자", "현재 약국 담당자",
            "유형", "경로", "수금방법", "판매액", "반품액", "수금액", "조정 증감", "약국 거래 후 잔액", "상태", "메모",
            "매입처", "매입처 코드", "입고처", "발주/요청번호", "매입액", "매입 반품액", "순매입액")
    }
}
