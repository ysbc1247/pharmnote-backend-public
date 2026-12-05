package com.pharmacy.backend.account.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class BulkUpsertAccountProductsRequest(
    @field:NotEmpty
    @field:Size(max = 100)
    @field:Valid
    val products: List<BulkAccountProductItemRequest>,
)
