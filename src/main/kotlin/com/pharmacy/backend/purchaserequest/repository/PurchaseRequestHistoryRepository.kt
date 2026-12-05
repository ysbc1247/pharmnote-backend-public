package com.pharmacy.backend.purchaserequest.repository

import com.pharmacy.backend.purchaserequest.dto.PurchaseRequestHistoryItemDto
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class PurchaseRequestHistoryRepository(private val jdbc: JdbcTemplate, private val mapper: tools.jackson.databind.ObjectMapper) {
    fun page(tenantId: UUID, requestId: UUID, from: Instant, until: Instant,
             beforeAt: Instant?, beforeId: UUID?, size: Int): List<PurchaseRequestHistoryItemDto> {
        val cursor = if (beforeAt == null) "" else "AND (a.occurred_at,a.audit_log_id)<(?,?)"
        val args = mutableListOf<Any>(tenantId, requestId, requestId.toString(), Timestamp.from(from), Timestamp.from(until))
        if (beforeAt != null) { args.add(Timestamp.from(beforeAt)); args.add(requireNotNull(beforeId)) }
        args.add(size)
        return jdbc.query(
            """SELECT a.audit_log_id,a.action_code,a.occurred_at,a.actor_user_id,u.name AS actor_name,
                a.metadata_json->>'lifecycle.schemaVersion' AS context_version,
                a.metadata_json->>'lifecycle.revisionNo' AS revision_no,
                a.metadata_json->>'lifecycle.fromStatus' AS from_status,
                a.metadata_json->>'lifecycle.toStatus' AS to_status,
                a.metadata_json->>'lifecycle.reasonCode' AS reason_code,
                a.metadata_json->>'lifecycle.memo' AS memo,
                a.metadata_json->>'lifecycle.lineRemarks' AS line_remarks
                FROM audit_log a LEFT JOIN application_user u
                  ON u.tenant_id=a.tenant_id AND u.user_id=a.actor_user_id
                WHERE a.tenant_id=? AND (
                  (a.target_type='purchase_request_header' AND a.target_id=? AND a.action_code IN (
                    'purchase_request.draft.created','purchase_request.draft.saved','purchase_request.submitted',
                    'purchase_request.withdrawn','purchase_request.reopened','purchase_request.review.started',
                    'purchase_request.returned','purchase_request.completed'))
                  OR (a.target_type='purchase_request_detail' AND a.action_code='purchase_request.price.adjusted'
                    AND a.metadata_json->>'purchaseRequestHeaderId'=?))
                  AND a.outcome='success' AND a.occurred_at>=? AND a.occurred_at<? $cursor
                ORDER BY a.occurred_at DESC,a.audit_log_id DESC LIMIT ?""",
            { row, _ ->
                val action = row.getString("action_code")
                val context = row.getString("context_version") == "1"
                PurchaseRequestHistoryItemDto(
                    id=row.getObject("audit_log_id",UUID::class.java), eventCode=action,
                    summary=SUMMARIES.getValue(action), occurredAt=row.getTimestamp("occurred_at").toInstant(),
                    actorUserId=row.getObject("actor_user_id",UUID::class.java),actorName=row.getString("actor_name"),
                    contextAvailable=context,revisionNo=if (context) row.getString("revision_no")?.toIntOrNull() else null,
                    fromStatus=if (context) row.getString("from_status") else null,
                    toStatus=if (context) row.getString("to_status") else null,
                    reasonCode=if (context && action=="purchase_request.returned") row.getString("reason_code") else null,
                    memo=if (context && action=="purchase_request.returned") row.getString("memo") else null,
                    lineRemarks=if (context && action=="purchase_request.returned") parseRemarks(row.getString("line_remarks")) else null,
                )
            }, *args.toTypedArray(),
        )
    }

    private fun parseRemarks(json: String?): List<com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineRemarkSnapshotDto>? = json?.let {
        runCatching {
            val rows=mapper.readValue(it,object : tools.jackson.core.type.TypeReference<List<com.pharmacy.backend.purchaserequest.dto.PurchaseRequestLineRemarkSnapshotDto>>() {})
            require(rows.size<=100 && rows.all { row -> row.remark.length<=500 })
            rows
        }.getOrNull()
    }

    private companion object {
        val SUMMARIES = mapOf(
            "purchase_request.draft.created" to "요청 작성",
            "purchase_request.draft.saved" to "요청 수정",
            "purchase_request.submitted" to "요청 제출",
            "purchase_request.withdrawn" to "제출 취소",
            "purchase_request.reopened" to "반송 요청 수정 시작",
            "purchase_request.review.started" to "매입처 확인 시작",
            "purchase_request.returned" to "요청 반송",
            "purchase_request.completed" to "출고완료",
            "purchase_request.price.adjusted" to "기존 단가 조정",
        )
    }
}
