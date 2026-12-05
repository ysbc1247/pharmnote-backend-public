package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class BulkCatalogFamilyRequest(
    @field:NotBlank
    @field:Size(max = 80)
    val clientKey: String,

    @field:Size(max = 50)
    val familyCode: String? = null,

    @field:NotBlank
    @field:Size(max = 160)
    val name: String,

    val categoryId: java.util.UUID? = null,

    @field:Min(0)
    val displayOrder: Int = 0,

    @field:Size(max = 1000)
    val memo: String? = null,

    val active: Boolean = true,

    @field:Valid
    @field:Size(min = 1, max = 50)
    val products: List<BulkCatalogProductRequest>,
)
