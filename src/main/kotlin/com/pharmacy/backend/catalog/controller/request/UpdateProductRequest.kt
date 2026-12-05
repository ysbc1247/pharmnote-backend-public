package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.util.UUID
import jakarta.validation.constraints.Min

data class UpdateProductRequest(
    @field:Size(max = 50, message = "{validation.code.size}")
    val code: String?,

    @field:NotBlank(message = "{validation.product.name.required}")
    @field:Size(max = 160, message = "{validation.product.name.size}")
    val name: String,

    @field:Size(max = 120, message = "{validation.product.nameAbbr.size}")
    val productNameAbbr: String? = null,

    @field:Size(max = 120, message = "{validation.manufacturer.size}")
    val manufacturerName: String?,

    @field:NotNull
    val categoryId: UUID?,

    val productFamilyId: UUID?,

    @field:Min(0)
    val familyDisplayOrder: Int?,

    @field:Pattern(
        regexp = "taxable|tax_exempt",
        message = "{validation.taxType.invalid}",
    )
    val taxType: String,

    @field:Pattern(
        regexp = "active|inactive",
        message = "{validation.status.invalid}",
    )
    val status: String,

    @field:Min(0)
    val versionToken: Long,

    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,
    @field:Size(max = 2000)
    val memo: String? = null,
)
