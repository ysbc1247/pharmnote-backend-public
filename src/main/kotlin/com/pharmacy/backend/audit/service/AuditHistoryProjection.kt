package com.pharmacy.backend.audit.service

import com.pharmacy.backend.audit.dto.AuditHistoryChangeDto
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

/** The reader never serializes raw AUD metadata, including for unknown historical schemas. */
@Component
class AuditHistoryProjection(private val objectMapper: ObjectMapper) {
    fun summary(action: String): String = when (action.removeSuffix(".summary")) {
        "catalog.product.deleted" -> "미사용 제품 삭제"
        "catalog.variant.deleted" -> "미사용 종류/사이즈 삭제"
        "catalog.product.created" -> "제품 등록"
        "catalog.product.updated" -> "제품 정보 변경"
        "catalog.product.activated", "catalog.product.deactivated", "catalog.product.status.changed" -> "제품 상태 변경"
        "catalog.product.code.changed" -> "제품 코드 변경"
        "catalog.variant.created" -> "옵션 등록"
        "catalog.variant.updated" -> "옵션 정보 변경"
        "catalog.pack_unit.created" -> "포장단위 등록"
        "catalog.pack_unit.updated" -> "포장단위 변경"
        else -> "업무 기록"
    }

    fun changes(action: String, version: String, raw: String?): List<AuditHistoryChangeDto> {
        if (version != SAFE_CATALOG_VERSION || action.removeSuffix(".summary") !in SAFE_CATALOG_ACTIONS || raw == null) return emptyList()
        val node = runCatching { objectMapper.readTree(raw) }.getOrNull() ?: return emptyList()
        return FIELD_LABELS.mapNotNull { (field, label) ->
            val before = node.path("before_$field").takeIf { it.isString }?.stringValue()
            val after = node.path("after_$field").takeIf { it.isString }?.stringValue()
            if (before == after) null else AuditHistoryChangeDto(field, label, before, after)
        }
    }

    companion object {
        const val SAFE_CATALOG_VERSION = "catalog-safe-v1"
        val SAFE_CATALOG_ACTIONS = setOf(
            "catalog.product.deleted", "catalog.variant.deleted",
            "catalog.product.created", "catalog.product.updated", "catalog.product.activated",
            "catalog.product.deactivated", "catalog.product.status.changed", "catalog.product.code.changed",
            "catalog.variant.created", "catalog.variant.updated", "catalog.pack_unit.created", "catalog.pack_unit.updated",
        )
        // Excludes prices, costs, policy values, free-form memo/reason and personal data.
        val FIELD_LABELS = linkedMapOf(
            "code" to "코드", "name" to "이름", "name_abbr" to "약칭", "active" to "활성 상태",
            "category" to "분류", "product_family_id" to "제품군", "family_display_order" to "표시 순서",
            "variant_name" to "옵션명", "variant_code" to "옵션 코드", "base_unit_code" to "최소단위",
            "pack_unit_name" to "포장단위명", "pack_unit_code" to "포장단위 코드",
            "base_quantity" to "최소단위 수량", "default_sales_unit" to "기본 판매단위",
            "default_purchase_unit" to "기본 매입단위", "default_supply_unit" to "기본 출고단위",
            "memo_present" to "메모 등록 여부",
            "size_option" to "사이즈", "display_order" to "표시 순서", "purchase_enabled" to "매입 사용",
        )
    }
}
