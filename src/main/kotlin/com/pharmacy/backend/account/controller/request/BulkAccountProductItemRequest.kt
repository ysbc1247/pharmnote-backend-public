package com.pharmacy.backend.account.controller.request

import jakarta.validation.Valid
import java.util.UUID

data class BulkAccountProductItemRequest(
    val productId: UUID,
    @field:Valid
    val settings: UpsertAccountProductRequest,
)
