package com.pharmacy.backend.catalog.controller.request

import com.pharmacy.backend.common.validation.WholeWonProposalPrice
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal
import java.time.LocalDate

data class CreateProductPricePeriodRequest(
    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999", description = "원 단위 정수 제안 가격")
    val defaultSaleUnitPrice: BigDecimal,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999", description = "원 단위 정수 제안 가격")
    val dispatchUnitPrice: BigDecimal,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999", description = "원 단위 정수 제안 가격")
    val recommendedRetailUnitPrice: BigDecimal,

    val effectiveFrom: LocalDate,

    val effectiveTo: LocalDate? = null,

    @field:NotBlank
    val changeReason: String,
)
