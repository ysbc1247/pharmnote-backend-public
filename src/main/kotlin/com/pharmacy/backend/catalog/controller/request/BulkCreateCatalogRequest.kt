package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class BulkCreateCatalogRequest(
    @field:NotBlank
    @field:Size(max = 500)
    val changeReason: String,

    @field:Valid
    @field:Size(max = 25)
    val families: List<BulkCatalogFamilyRequest> = emptyList(),

    @field:Valid
    @field:Size(max = 50)
    val independentProducts: List<BulkCatalogProductRequest> = emptyList(),
    @field:Size(min = 1, max = 120)
    val idempotencyKey: String? = null,
)
