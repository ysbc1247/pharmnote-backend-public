package com.pharmacy.backend.receivable.controller.request

import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.LocalDate

data class CreateInitialReceivableRequest(
    @field:Schema(example = "150000", minimum = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    val amount: BigDecimal,

    @field:Schema(example = "2026-08-23", requiredMode = Schema.RequiredMode.REQUIRED)
    val effectiveBusinessDate: LocalDate,

    @field:Schema(example = "시스템 도입 전 미수금", requiredMode = Schema.RequiredMode.REQUIRED)
    val memo: String,

    @field:Schema(example = "initial-receivable-1", requiredMode = Schema.RequiredMode.REQUIRED)
    val idempotencyKey: String,

    @field:Schema(example = "0", minimum = "0", requiredMode = Schema.RequiredMode.REQUIRED)
    val expectedReceivableVersion: Long,
)
