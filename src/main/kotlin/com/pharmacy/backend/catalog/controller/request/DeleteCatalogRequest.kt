package com.pharmacy.backend.catalog.controller.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class DeleteCatalogRequest(
    @field:NotBlank @field:Size(max = 500) val changeReason: String,
)
