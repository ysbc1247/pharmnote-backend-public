package com.pharmacy.backend.visit.service

import com.pharmacy.backend.account.service.RecommendedSalePriceResolution
import com.pharmacy.backend.audit.dto.SecurityAuditCommandDto
import com.pharmacy.backend.audit.service.SecurityAuditService
import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import com.pharmacy.backend.common.security.ActorDto
import com.pharmacy.backend.sales.dto.FrozenSalePriceDto
import com.pharmacy.backend.sales.service.LinkedReturnOriginal
import com.pharmacy.backend.visit.dto.VisitLinePriceDto
import com.pharmacy.backend.visit.entity.VisitSessionDetailEntity
import java.math.BigDecimal
import java.time.Clock
import org.springframework.stereotype.Service

@Service
class VisitLinePriceService(private val clock: Clock, private val audit: SecurityAuditService,
    private val linkedReturns: com.pharmacy.backend.sales.service.LinkedSalesReturnService) {
    fun frozen(line: VisitSessionDetailEntity): FrozenSalePriceDto? {
        val source = line.recommendedPriceSourceType ?: return null
        val id = line.recommendedPriceSourceId ?: return null
        val date = line.recommendedPriceReferenceDate ?: return null
        val value = line.recommendedUnitPrice ?: return null
        return FrozenSalePriceDto(value, source, id, date, line.priceOverriddenByUserId, line.priceOverriddenAt)
    }

    fun resolve(actor: ActorDto, lineType: String, current: VisitSessionDetailEntity?,
        recommendation: RecommendedSalePriceResolution?, original: LinkedReturnOriginal?,
        actualPrice: BigDecimal?, reason: String?, quantity: Int): VisitLinePriceDto {
        if (lineType == "sample") return VisitLinePriceDto(null, BigDecimal.ZERO, null)
        val previous = current?.let(::frozen)?.takeIf { current.originalSalesTransactionDetailId == original?.detail?.id }
        val base = original?.let { FrozenSalePriceDto(it.detail.unitPriceSnapshot, "original_sale", it.detail.id, it.businessDate) }
            ?: previous ?: recommendation?.let { FrozenSalePriceDto(it.recommendedPrice, it.sourceType, it.sourceId, it.referenceDate) }
            ?: throw BusinessException(ErrorCode.VISIT_PRICE_SNAPSHOT_REQUIRED)
        val normalizedReason = reason?.trim()?.takeIf(String::isNotEmpty)
        val actual = if (original != null || normalizedReason == null) base.recommendedPrice else actualPrice ?: base.recommendedPrice
        if (actual.signum() <= 0 || actual.stripTrailingZeros().scale() > 4) throw BusinessException(ErrorCode.VALIDATION_FAILED)
        val overridden = actual.compareTo(base.recommendedPrice) != 0
        val unchangedOverride = overridden && previous?.overriddenByUserId != null && previous.overriddenAt != null &&
            current.saleUnitPrice?.compareTo(actual) == 0 && current.priceChangeReason == normalizedReason
        return VisitLinePriceDto(base.copy(
            overriddenByUserId = if (!overridden) null else if (unchangedOverride) previous.overriddenByUserId else actor.userId,
            overriddenAt = if (!overridden) null else if (unchangedOverride) previous.overriddenAt else clock.instant(),
        ), actual, normalizedReason.takeIf { overridden }, original?.let { linkedReturns.amount(it, quantity) })
    }

    fun apply(actor: ActorDto, line: VisitSessionDetailEntity, price: VisitLinePriceDto, newLine: Boolean = false) {
        val oldActual = line.saleUnitPrice
        val oldReason = line.priceChangeReason
        val oldOverride = line.priceOverriddenByUserId
        val snapshot = price.frozen
        if ((price.overrideReason != null || oldOverride != null) &&
            (newLine || oldActual?.compareTo(price.actualPrice) != 0 || oldReason != price.overrideReason ||
                line.priceOverriddenAt != snapshot?.overriddenAt)) {
            audit.record(SecurityAuditCommandDto(
                tenantId = actor.tenantId, actorUserId = actor.userId, action = "visit_session.price.overridden",
                entityType = "visit_session_detail", entityId = line.id,
                metadata = mapOf("before_actual_price" to (if (newLine) snapshot?.recommendedPrice else oldActual).toString(),
                    "after_actual_price" to price.actualPrice.toPlainString(),
                    "recommended_price" to snapshot?.recommendedPrice.toString(),
                    "price_source_type" to snapshot?.sourceType.orEmpty(), "price_source_id" to snapshot?.sourceId.toString(),
                    "price_reference_date" to snapshot?.referenceDate.toString(), "reason" to price.overrideReason.orEmpty()),
            ))
        }
        line.recommendedUnitPrice = snapshot?.recommendedPrice ?: BigDecimal.ZERO
        line.saleUnitPrice = price.actualPrice
        line.priceChangeReason = price.overrideReason
        line.recommendedPriceSourceType = snapshot?.sourceType
        line.recommendedPriceSourceId = snapshot?.sourceId
        line.recommendedPriceReferenceDate = snapshot?.referenceDate
        line.priceOverriddenByUserId = snapshot?.overriddenByUserId
        line.priceOverriddenAt = snapshot?.overriddenAt
        price.linkedReturnAmount?.let { line.signedLineAmount = it }
    }
}
