package com.pharmacy.backend.catalog.controller.request

import com.pharmacy.backend.common.validation.WholeWonProposalPrice
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class BulkCatalogProductRequest(
    @field:NotBlank
    @field:Size(max = 80)
    val clientKey: String,

    @field:Size(max = 50)
    val code: String? = null,

    @field:NotBlank
    @field:Size(max = 160)
    val name: String,

    @field:Size(max = 120)
    val productNameAbbr: String? = null,

    @field:NotNull
    val categoryId: java.util.UUID?,

    @field:DecimalMin("0")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999", description = "원 단위 정수 제안 가격")
    val defaultSalePrice: BigDecimal,

    val activate: Boolean = true,

    @field:Valid
    @field:Size(min = 1, max = 50)
    val variants: List<BulkCatalogVariantRequest>,
    val existingFamilyId: java.util.UUID? = null,
    @field:DecimalMin("0")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999")
    val dispatchUnitPrice: BigDecimal? = null,
    @field:DecimalMin("0")
    @field:WholeWonProposalPrice
    @field:Schema(multipleOf = 1.0, maximum = "999999999999999999")
    val recommendedRetailUnitPrice: BigDecimal? = null,
)
