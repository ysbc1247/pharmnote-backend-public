package com.pharmacy.backend.supply.controller.response

import com.pharmacy.backend.supply.dto.InternalReceivableEntryPage
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant

@Schema(name = "InternalReceivableEntryPage")
data class InternalReceivableEntryPageResponse(
    val items: List<InternalReceivableEntryRowResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Long,
    val amountDelta: BigDecimal,
    val owner: InternalReceivableOwnerRowResponse,
    val timezone: String,
    val generatedAt: Instant,
) {
    companion object {
        fun from(dto: InternalReceivableEntryPage) = InternalReceivableEntryPageResponse(
            items = dto.items.map(InternalReceivableEntryRowResponse::from),
            page = dto.page,
            size = dto.size,
            totalElements = dto.totalElements,
            totalPages = dto.totalPages,
            amountDelta = dto.amountDelta,
            owner = dto.owner.let(InternalReceivableOwnerRowResponse::from),
            timezone = dto.timezone,
            generatedAt = dto.generatedAt,
        )
    }
}
