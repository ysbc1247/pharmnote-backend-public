package com.pharmacy.backend.account.controller.request

import com.pharmacy.backend.common.validation.WholeWonProposalPrice
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Null
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDate

data class UpsertAccountProductRequest(
    @field:Schema(deprecated = true, description = "이전 클라이언트 호환 필드; 표시 순서는 displayOrder 사용")
    val preferred: Boolean = false,

    @field:Null
    @field:Schema(deprecated = true, description = "지원하지 않는 이전 필드; null만 허용")
    val priceFloor: BigDecimal? = null,

    @field:DecimalMin(value = "0", inclusive = false)
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999", description = "양의 원 단위 정수 제안 가격; null이면 가격과 적용일 모두 없음")
    val accountDefaultPrice: BigDecimal?,

    @field:Null
    @field:Schema(deprecated = true, description = "저장하지 않는 이전 필드; 변경 사유는 changeReason 사용")
    val note: String? = null,

    @field:Pattern(regexp = "active|inactive", message = "{validation.status.invalid}")
    val status: String,

    val accountSalePriceEffectiveFrom: LocalDate?,

    @field:Min(0)
    val displayOrder: Int? = null,

    @field:Size(max = 500)
    val changeReason: String? = null,

    @field:Min(0)
    @field:Schema(description = "기존 매핑 변경 시 최근 조회 응답의 versionToken 필수")
    val versionToken: Long? = null,
)
