package com.pharmacy.backend.courier.controller.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import java.util.UUID

data class CreateCourierRequestRequest(
    val accountId: UUID,
    val fulfillmentSourceType: String = "external_supplier",
    val supplierId: UUID?,
    val fulfillmentStockLocationId: UUID? = null,
    @field:NotEmpty
    @field:Size(max = 100)
    @field:Valid
    val lines: List<CourierRequestLineRequest>,
    @field:Size(max = 1000)
    val note: String?,
    @field:NotBlank
    @field:Size(max = 100)
    val idempotencyKey: String,
)
