package com.pharmacy.backend.catalog.service

import com.pharmacy.backend.audit.dto.CatalogAuditSnapshotDto
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.repository.AuditEventRepository
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.catalog.dto.CatalogDeletionBlockerDto
import com.pharmacy.backend.catalog.dto.CatalogDeletionCandidateDto
import com.pharmacy.backend.catalog.dto.CatalogDeletionPreviewDto
import com.pharmacy.backend.catalog.dto.CatalogDeletionResultDto
import com.pharmacy.backend.catalog.dto.CatalogDeletionTargetDto
import com.pharmacy.backend.catalog.dto.DeleteCatalogCommandDto
import com.pharmacy.backend.catalog.repository.CatalogDeletionRepository
import com.pharmacy.backend.catalog.repository.CatalogMutationLockRepository
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.common.security.ProductManagementAuthorizationService
import java.security.MessageDigest
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper

@Service
class CatalogDeletionService(
    private val repository: CatalogDeletionRepository,
    private val authorization: ProductManagementAuthorizationService,
    private val catalogLock: CatalogMutationLockRepository,
    private val auditRepository: AuditEventRepository,
    private val audit: SecurityAuditService,
    private val json: ObjectMapper,
) {
    @Transactional(readOnly = true)
    fun preview(actor: ActorDto, productId: UUID, variantIds: List<UUID>, includeProduct: Boolean = true): CatalogDeletionPreviewDto {
        authorization.requireManageFresh(actor)
        if (variantIds.size > 100 || (!includeProduct && variantIds.isEmpty())) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val ids = variantIds.distinct()
        val candidates = repository.preview(actor.tenantId,productId,ids,includeProduct)
        val product = candidates.singleOrNull { it.targetType == "product" }
        if (includeProduct && product == null) throw BusinessException(ErrorCode.PRODUCT_NOT_FOUND)
        val variants = candidates.filter { it.targetType == "variant" }
        if (variants.size != ids.size) throw BusinessException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND)
        return CatalogDeletionPreviewDto(product?.let(::target),variants.map(::target))
    }

    @Transactional
    fun delete(command: DeleteCatalogCommandDto): CatalogDeletionResultDto {
        authorization.requireManageFresh(command.actor)
        val version = command.previewVersion.trim().removeSurrounding("\"")
        val reason = command.changeReason.trim()
        if (!version.matches(Regex("[0-9a-f]{64}")) || reason.isBlank() || reason.length > 500 ||
            command.idempotencyKey.isBlank() || command.idempotencyKey.length > 100) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val type = if (command.productVariantId == null) "product" else "variant"
        val action = "catalog.$type.deleted"
        val targetId = command.productVariantId ?: command.productId
        val hash = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(listOf(
            command.productId,command.productVariantId,version,reason))).joinToString("") { "%02x".format(it) }
        auditRepository.acquireIdempotencyLock(command.actor.tenantId,action,command.idempotencyKey)
        authorization.requireManageFresh(command.actor)
        auditRepository.findByTenantIdAndActionAndIdempotencyKey(command.actor.tenantId,action,command.idempotencyKey)?.let {
            if (it.actorUserId != command.actor.userId || it.entityId != targetId || it.payloadHash != hash) throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            return CatalogDeletionResultDto(type,command.productId,command.productVariantId,true)
        }
        catalogLock.acquire(command.actor.tenantId)
        repository.lockClosure(command.actor.tenantId,command.productId,command.productVariantId)
        // Separate READ COMMITTED statement after the locks: a writer which won first is now visible.
        val latest = preview(command.actor,command.productId,listOfNotNull(command.productVariantId),includeProduct=command.productVariantId == null)
        val selected = if (command.productVariantId == null) requireNotNull(latest.product) else latest.variants.single()
        if (selected.previewVersion != version) throw BusinessException(ErrorCode.CATALOG_DELETE_VERSION_CONFLICT)
        if (!selected.allowed) throw BusinessException(ErrorCode.CATALOG_DELETE_BLOCKED)
        if (repository.deleteMasters(command.actor.tenantId,command.productId,command.productVariantId) != 1) throw BusinessException(ErrorCode.CATALOG_DELETE_VERSION_CONFLICT)
        audit.recordCatalog(SecurityAuditCommandDto(command.actor.tenantId,command.actor.userId,action,
            if (type == "product") "product" else "product_variant",targetId,
            metadata=mapOf("change_reason" to reason,"product_id" to command.productId.toString(),
                "deleted_dependencies" to json.writeValueAsString(selected.dependencies)),
            idempotencyKey=command.idempotencyKey,payloadHash=hash,resultReferenceId=targetId),
            before=if (type == "product") CatalogAuditSnapshotDto(name=selected.name,code=selected.code)
                else CatalogAuditSnapshotDto(variantName=selected.name,variantCode=selected.code),after=null)
        return CatalogDeletionResultDto(type,command.productId,command.productVariantId,true)
    }

    private fun target(candidate: CatalogDeletionCandidateDto): CatalogDeletionTargetDto {
        val codes = candidate.blockerCodes +
            (if (candidate.lastActiveVariant) listOf("last_active_variant") else emptyList()) +
            (if (candidate.activeFamilyMinimum) listOf("active_family_min_products") else emptyList())
        val blockers = codes.distinct().map { CatalogDeletionBlockerDto(it, MESSAGES.getValue(it)) }
        return CatalogDeletionTargetDto(candidate.targetType,candidate.productId,candidate.productVariantId,candidate.name,candidate.code,
            blockers.isEmpty(),blockers,candidate.dependencies,candidate.previewVersion)
    }

    companion object {
        private val MESSAGES = mapOf(
            "visits" to "방문 입력 또는 처리 내역이 있어 삭제할 수 없습니다.",
            "orders" to "주문 요청 내역이 있어 삭제할 수 없습니다.",
            "courier_requests" to "택배 요청 내역이 있어 삭제할 수 없습니다.",
            "courier_shipments" to "택배 출고 내역이 있어 삭제할 수 없습니다.",
            "purchase_requests" to "매입 요청 내역이 있어 삭제할 수 없습니다.",
            "purchases" to "매입 내역이 있어 삭제할 수 없습니다.",
            "internal_supply" to "내부 공급 내역이 있어 삭제할 수 없습니다.",
            "sales" to "판매 또는 반품 내역이 있어 삭제할 수 없습니다.",
            "stock_balance" to "재고 잔액 기록이 있어 삭제할 수 없습니다.",
            "inventory_movement" to "재고 이동 내역이 있어 삭제할 수 없습니다.",
            "return_inspection" to "반품 검수 내역이 있어 삭제할 수 없습니다.",
            "statements" to "거래명세서 내역이 있어 삭제할 수 없습니다.",
            "price_provenance" to "거래 단가의 근거로 사용되어 삭제할 수 없습니다.",
            "business_snapshot" to "업무 이력에 저장된 항목이므로 삭제할 수 없습니다.",
            "unresolved_snapshot" to "확인할 수 없는 과거 업무 이력이 있어 관리자 확인이 필요합니다.",
            "last_active_variant" to "사용 중인 제품에는 사용 중인 종류/사이즈가 최소 1개 필요합니다.",
            "active_family_min_products" to "사용 중인 제품군에는 제품이 최소 2개 필요합니다. 제품군 설정을 먼저 변경해 주세요.",
        )
    }
}
