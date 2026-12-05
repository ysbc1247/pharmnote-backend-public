package com.pharmacy.backend.courier.controller.request

import java.math.BigDecimal
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

data class CompleteCourierRequestRequest(
    @field:NotEmpty
    @field:Size(max = 100)
    @field:Valid
    val lines: List<CompleteCourierRequestLineRequest>,
    @field:Size(max = 100)
    val supplierStatementNumber: String?,
    @field:Size(max = 1000)
    val note: String?,
    @field:NotBlank
    @field:Size(max = 100)
    val idempotencyKey: String,
    @field:io.swagger.v3.oas.annotations.media.Schema(requiredMode = io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "999999999999", multipleOf = 1.0)
    val shippingFee: BigDecimal? = null,
)
