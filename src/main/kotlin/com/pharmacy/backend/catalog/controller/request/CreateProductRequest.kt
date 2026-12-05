package com.pharmacy.backend.catalog.controller.request

import io.swagger.v3.oas.annotations.media.Schema
import com.pharmacy.backend.common.validation.WholeWonProposalPrice
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID
import jakarta.validation.constraints.Min

data class CreateProductRequest(
    @field:Size(max = 50, message = "{validation.code.size}")
    val code: String? = null,

    @field:NotBlank(message = "{validation.product.name.required}")
    @field:Size(max = 160, message = "{validation.product.name.size}")
    val name: String,

    @field:Size(max = 120, message = "{validation.product.nameAbbr.size}")
    val productNameAbbr: String? = null,

    @field:NotNull
    val categoryId: UUID?,

    val productFamilyId: UUID?,

    @field:Min(0)
    val familyDisplayOrder: Int?,

    @field:DecimalMin(value = "0", message = "{validation.price.nonNegative}")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999", description = "원 단위 정수 제안 가격")
    val defaultSalePrice: BigDecimal,

    @field:NotBlank
    @field:Size(max = 500)
    val priceChangeReason: String,
    @field:NotBlank
    @field:Size(max = 20)
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "EA")
    val baseUnitCode: String = "EA",
    @field:Size(max = 2000)
    val memo: String? = null,
)
